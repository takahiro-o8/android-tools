#!/usr/bin/env python3
"""非公開リポジトリの GitHub Actions 月間無料枠消化率とペースメーカーを判定する。

手元の `gh api` 読み取りのみで行い（Actions 0 分消費）、GO 後のビルド・公開を
確認なしで自動実行してよいか（AUTO_OK）か、オーナー確認が必要か（CONFIRM_REQUIRED）を返す。

終了コード:
  0: AUTO_OK（ペースメーカー以下・月間無料枠以内・Artifacts 容量以内）
  1: CONFIRM_REQUIRED（いずれかを超過、または API 取得失敗で判定不能）
  2: CLI 引数エラー
"""

from __future__ import annotations

import argparse
import calendar
import concurrent.futures
import dataclasses
import datetime
import json
import math
import subprocess
import sys
from typing import Any, Callable

DEFAULT_MONTHLY_LIMIT = 2000
DEFAULT_SAFE_LIMIT = DEFAULT_MONTHLY_LIMIT
DEFAULT_MINUTES_PER_RUN = 12
DEFAULT_ARTIFACT_LIMIT_MB = 500.0
DEFAULT_ARTIFACT_SAFE_MB = 400.0
DEFAULT_RESET_DAY = 1
DEFAULT_MAX_WORKERS = 6


@dataclasses.dataclass(frozen=True)
class RepoUsage:
    name: str
    completed_runs: int
    active_runs: int
    minutes: int
    active_artifacts: int
    artifact_bytes: int


@dataclasses.dataclass(frozen=True)
class BudgetResult:
    decision: str
    reasons: tuple[str, ...]
    cycle_start: datetime.datetime
    cycle_end: datetime.datetime
    elapsed_days: int
    total_days: int
    pacemaker_pct: float
    pacemaker_minutes: float
    used_minutes: int
    planned_runs: int
    minutes_per_run: int
    planned_minutes: int
    projected_minutes: int
    monthly_limit: int
    safe_limit: int
    used_pct: float
    projected_pct: float
    artifact_mb: float
    artifact_limit_mb: float
    artifact_safe_mb: float
    active_runs: int
    repo_count: int
    per_repo: tuple[RepoUsage, ...] = ()


def parse_iso_utc(value: str) -> datetime.datetime:
    """ISO 8601 文字列を UTC の aware datetime に変換する。"""
    dt = datetime.datetime.fromisoformat(value.replace("Z", "+00:00"))
    if dt.tzinfo is None:
        return dt.replace(tzinfo=datetime.timezone.utc)
    return dt.astimezone(datetime.timezone.utc)


def _clamp_day(year: int, month: int, day: int) -> int:
    return min(day, calendar.monthrange(year, month)[1])


def _shift_month(year: int, month: int, delta: int) -> tuple[int, int]:
    total = (year * 12 + (month - 1)) + delta
    return divmod(total, 12)[0], (total % 12) + 1


def compute_cycle_window(
    now_utc: datetime.datetime,
    reset_day: int = DEFAULT_RESET_DAY,
) -> tuple[datetime.datetime, datetime.datetime, int, int]:
    """現在時刻（UTC）を含む課金サイクル [start, end) と経過日数・総日数を返す。"""
    if not 1 <= reset_day <= 31:
        raise ValueError(f"reset_day は 1〜31 を指定してください: {reset_day}")
    if now_utc.tzinfo is None:
        now_utc = now_utc.replace(tzinfo=datetime.timezone.utc)
    else:
        now_utc = now_utc.astimezone(datetime.timezone.utc)

    this_month_reset = datetime.datetime(
        now_utc.year,
        now_utc.month,
        _clamp_day(now_utc.year, now_utc.month, reset_day),
        0,
        0,
        0,
        tzinfo=datetime.timezone.utc,
    )
    if now_utc >= this_month_reset:
        start = this_month_reset
        next_y, next_m = _shift_month(now_utc.year, now_utc.month, 1)
        end = datetime.datetime(
            next_y,
            next_m,
            _clamp_day(next_y, next_m, reset_day),
            0,
            0,
            0,
            tzinfo=datetime.timezone.utc,
        )
    else:
        prev_y, prev_m = _shift_month(now_utc.year, now_utc.month, -1)
        start = datetime.datetime(
            prev_y,
            prev_m,
            _clamp_day(prev_y, prev_m, reset_day),
            0,
            0,
            0,
            tzinfo=datetime.timezone.utc,
        )
        end = this_month_reset

    total_days = max(1, (end - start).days)
    # 日数切り上げ（初日 = 1 日目）にして月初 1 日目から無理なく自動実行できるようにする
    elapsed_days = min(total_days, max(1, (now_utc - start).days + 1))
    return start, end, elapsed_days, total_days


def estimate_run_minutes(
    run: dict[str, Any],
    cycle_start: datetime.datetime,
    cycle_end: datetime.datetime,
    now_utc: datetime.datetime,
    minutes_per_run: int = DEFAULT_MINUTES_PER_RUN,
) -> tuple[int, bool]:
    """単一ワークフロー実行の消費分数（1 分単位切り上げ）と進行中フラグを返す。"""
    if run.get("conclusion") == "skipped":
        return 0, False

    start_raw = run.get("run_started_at") or run.get("created_at")
    if not start_raw:
        return 0, False
    start = parse_iso_utc(start_raw)
    if not (cycle_start <= start < cycle_end):
        return 0, False

    status = run.get("status")
    if status == "completed":
        end_raw = run.get("updated_at")
        if not end_raw:
            return 0, False
        end = parse_iso_utc(end_raw)
        seconds = (end - start).total_seconds()
        if seconds <= 0:
            return 0, False
        return math.ceil(seconds / 60.0), False

    # 進行中・待機中のランは経過時間と標準見積もりの大きい方を安全側で計上する
    elapsed_sec = max(0.0, (now_utc - start).total_seconds())
    elapsed_min = math.ceil(elapsed_sec / 60.0) if elapsed_sec > 0 else 0
    return max(elapsed_min, minutes_per_run), True


def evaluate_budget(
    *,
    per_repo: list[RepoUsage],
    now_utc: datetime.datetime,
    planned_runs: int = 1,
    minutes_per_run: int = DEFAULT_MINUTES_PER_RUN,
    monthly_limit: int = DEFAULT_MONTHLY_LIMIT,
    safe_limit: int | None = None,
    artifact_limit_mb: float = DEFAULT_ARTIFACT_LIMIT_MB,
    artifact_safe_mb: float = DEFAULT_ARTIFACT_SAFE_MB,
    reset_day: int = DEFAULT_RESET_DAY,
) -> BudgetResult:
    """集計結果から自動実行の可否（AUTO_OK / CONFIRM_REQUIRED）を判定する。"""
    if planned_runs < 0:
        raise ValueError("planned_runs は 0 以上を指定してください")
    if minutes_per_run <= 0:
        raise ValueError("minutes_per_run は 1 以上を指定してください")
    if monthly_limit <= 0:
        raise ValueError("monthly_limit は 1 以上を指定してください")
    effective_safe_limit = monthly_limit if safe_limit is None else safe_limit
    if effective_safe_limit <= 0:
        raise ValueError("safe_limit は 1 以上を指定してください")

    cycle_start, cycle_end, elapsed_days, total_days = compute_cycle_window(
        now_utc, reset_day=reset_day
    )
    pacemaker_ratio = elapsed_days / total_days
    pacemaker_pct = pacemaker_ratio * 100.0
    pacemaker_minutes = monthly_limit * pacemaker_ratio

    used_minutes = sum(r.minutes for r in per_repo)
    active_runs = sum(r.active_runs for r in per_repo)
    artifact_bytes = sum(r.artifact_bytes for r in per_repo)
    artifact_mb = artifact_bytes / (1024.0 * 1024.0)

    planned_minutes = planned_runs * minutes_per_run
    projected_minutes = used_minutes + planned_minutes
    used_pct = (used_minutes / monthly_limit) * 100.0
    projected_pct = (projected_minutes / monthly_limit) * 100.0

    reasons: list[str] = []
    if projected_minutes > pacemaker_minutes:
        reasons.append(
            f"予定後消化率 {projected_pct:.1f}%（{projected_minutes:,}分）が"
            f"ペースメーカー {pacemaker_pct:.1f}%（{pacemaker_minutes:,.0f}分）を超過"
        )
    if projected_minutes > effective_safe_limit:
        if effective_safe_limit == monthly_limit:
            reasons.append(
                f"予定後合計 {projected_minutes:,}分 が月間無料枠 {monthly_limit:,}分（100%）を超過"
            )
        else:
            safe_pct = (effective_safe_limit / monthly_limit) * 100.0
            reasons.append(
                f"予定後合計 {projected_minutes:,}分 が安全上限 {effective_safe_limit:,}分（{safe_pct:.0f}%）を超過"
            )
    if artifact_mb > artifact_safe_mb:
        art_safe_pct = (artifact_safe_mb / artifact_limit_mb) * 100.0
        reasons.append(
            f"有効Artifacts容量 {artifact_mb:.1f}MB が安全上限 "
            f"{artifact_safe_mb:.0f}MB（{art_safe_pct:.0f}%）を超過"
        )

    decision = "AUTO_OK" if not reasons else "CONFIRM_REQUIRED"
    return BudgetResult(
        decision=decision,
        reasons=tuple(reasons),
        cycle_start=cycle_start,
        cycle_end=cycle_end,
        elapsed_days=elapsed_days,
        total_days=total_days,
        pacemaker_pct=pacemaker_pct,
        pacemaker_minutes=pacemaker_minutes,
        used_minutes=used_minutes,
        planned_runs=planned_runs,
        minutes_per_run=minutes_per_run,
        planned_minutes=planned_minutes,
        projected_minutes=projected_minutes,
        monthly_limit=monthly_limit,
        safe_limit=effective_safe_limit,
        used_pct=used_pct,
        projected_pct=projected_pct,
        artifact_mb=artifact_mb,
        artifact_limit_mb=artifact_limit_mb,
        artifact_safe_mb=artifact_safe_mb,
        active_runs=active_runs,
        repo_count=len(per_repo),
        per_repo=tuple(sorted(per_repo, key=lambda r: r.name)),
    )


def format_summary(result: BudgetResult, *, verbose: bool = False) -> str:
    """AI のトークン消費を抑えた短い要約テキストを生成する。"""
    cycle_end_inclusive = (result.cycle_end - datetime.timedelta(days=1)).strftime("%Y-%m-%d")
    cycle_start_str = result.cycle_start.strftime("%Y-%m-%d")
    active_note = f"（うち進行中{result.active_runs}件）" if result.active_runs else ""
    safe_part = (
        f" / 安全上限: {result.safe_limit:,}分 ({(result.safe_limit / result.monthly_limit) * 100.0:.0f}%)"
        if result.safe_limit != result.monthly_limit
        else ""
    )

    lines = [
        f"DECISION={result.decision}",
        (
            f"利用状況: {result.used_minutes:,}分/{result.monthly_limit:,}分 ({result.used_pct:.1f}%)"
            f"{active_note} + 予定{result.planned_minutes:,}分({result.planned_runs}回) = "
            f"{result.projected_minutes:,}分 ({result.projected_pct:.1f}%)"
        ),
        (
            f"ペースメーカー: {result.pacemaker_pct:.1f}% "
            f"({result.elapsed_days}/{result.total_days}日, UTC {cycle_start_str}〜{cycle_end_inclusive})"
            f"{safe_part}"
        ),
        (
            f"Artifacts: {result.artifact_mb:.1f}MB/{result.artifact_limit_mb:.0f}MB "
            f"(安全上限 {result.artifact_safe_mb:.0f}MB) / 対象: 非公開{result.repo_count}リポジトリ"
        ),
    ]
    if result.reasons:
        lines.append("理由: " + "；".join(result.reasons))
    if verbose and result.per_repo:
        lines.append("内訳:")
        for repo in result.per_repo:
            art_mb = repo.artifact_bytes / (1024.0 * 1024.0)
            active_part = f"+進行中{repo.active_runs}" if repo.active_runs else ""
            lines.append(
                f"  - {repo.name}: {repo.minutes:,}分 ({repo.completed_runs}回{active_part}), "
                f"Artifacts {art_mb:.1f}MB ({repo.active_artifacts}件)"
            )
    return "\n".join(lines)


def _default_gh_api(endpoint: str) -> Any:
    proc = subprocess.run(
        ["gh", "api", endpoint],
        capture_output=True,
        text=True,
        check=False,
    )
    if proc.returncode != 0:
        detail = (proc.stderr or proc.stdout).strip().splitlines()
        msg = detail[0] if detail else f"exit={proc.returncode}"
        raise RuntimeError(f"gh api 失敗 ({endpoint}): {msg}")
    return json.loads(proc.stdout)


def list_private_repos(
    gh_api: Callable[[str], Any],
    owner_filter: str | None = None,
) -> list[str]:
    """認証ユーザーが所有する非公開リポジトリ（owner/repo 形式）を全件取得する。"""
    repos: list[str] = []
    page = 1
    while True:
        items = gh_api(f"/user/repos?affiliation=owner&per_page=100&page={page}")
        if not isinstance(items, list):
            raise RuntimeError("リポジトリ一覧の形式が不正です")
        if not items:
            break
        for repo in items:
            if not repo.get("private"):
                continue
            full_name = repo.get("full_name", "")
            if not full_name:
                continue
            if owner_filter and not full_name.startswith(f"{owner_filter}/"):
                continue
            repos.append(full_name)
        if len(items) < 100:
            break
        page += 1
    return sorted(repos)


def fetch_repo_usage(
    full_name: str,
    *,
    cycle_start: datetime.datetime,
    cycle_end: datetime.datetime,
    now_utc: datetime.datetime,
    minutes_per_run: int,
    gh_api: Callable[[str], Any],
) -> RepoUsage:
    """1 リポジトリ分の当サイクル Actions 実行時間と有効 Artifacts 容量を取得する。"""
    # 境界での取りこぼしを防ぐため前日から取得し、Python 側で厳密にサイクル範囲を絞る
    query_since = (cycle_start - datetime.timedelta(days=1)).strftime("%Y-%m-%d")

    completed_runs = 0
    active_runs = 0
    total_minutes = 0
    page = 1
    while True:
        data = gh_api(
            f"/repos/{full_name}/actions/runs?per_page=100&page={page}&created=>={query_since}"
        )
        runs = data.get("workflow_runs", [])
        if not runs:
            break
        for run in runs:
            minutes, is_active = estimate_run_minutes(
                run,
                cycle_start=cycle_start,
                cycle_end=cycle_end,
                now_utc=now_utc,
                minutes_per_run=minutes_per_run,
            )
            if is_active:
                active_runs += 1
                total_minutes += minutes
            elif minutes > 0:
                completed_runs += 1
                total_minutes += minutes
        if len(runs) < 100:
            break
        page += 1

    active_artifacts = 0
    artifact_bytes = 0
    page = 1
    while True:
        data = gh_api(f"/repos/{full_name}/actions/artifacts?per_page=100&page={page}")
        artifacts = data.get("artifacts", [])
        if not artifacts:
            break
        for art in artifacts:
            if art.get("expired"):
                continue
            active_artifacts += 1
            artifact_bytes += int(art.get("size_in_bytes") or 0)
        if len(artifacts) < 100:
            break
        page += 1

    short_name = full_name.split("/", 1)[-1]
    return RepoUsage(
        name=short_name,
        completed_runs=completed_runs,
        active_runs=active_runs,
        minutes=total_minutes,
        active_artifacts=active_artifacts,
        artifact_bytes=artifact_bytes,
    )


def collect_usage(
    *,
    now_utc: datetime.datetime,
    reset_day: int = DEFAULT_RESET_DAY,
    minutes_per_run: int = DEFAULT_MINUTES_PER_RUN,
    owner_filter: str | None = None,
    gh_api: Callable[[str], Any] = _default_gh_api,
    max_workers: int = DEFAULT_MAX_WORKERS,
) -> list[RepoUsage]:
    """全非公開リポジトリの使用量を並列取得する。"""
    cycle_start, cycle_end, _, _ = compute_cycle_window(now_utc, reset_day=reset_day)
    repos = list_private_repos(gh_api, owner_filter=owner_filter)
    if not repos:
        return []

    workers = max(1, min(max_workers, len(repos)))
    with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:
        futures = [
            pool.submit(
                fetch_repo_usage,
                full_name,
                cycle_start=cycle_start,
                cycle_end=cycle_end,
                now_utc=now_utc,
                minutes_per_run=minutes_per_run,
                gh_api=gh_api,
            )
            for full_name in repos
        ]
        return [f.result() for f in futures]


def _build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="GitHub Actions 月間無料枠の消化率とペースメーカーを判定する"
    )
    parser.add_argument(
        "--planned-runs",
        type=int,
        default=1,
        help="これから実行予定のワークフロー回数（既定: 1）",
    )
    parser.add_argument(
        "--minutes-per-run",
        type=int,
        default=DEFAULT_MINUTES_PER_RUN,
        help="1 回あたりの見積もり分数（既定: 12）",
    )
    parser.add_argument(
        "--monthly-limit",
        type=int,
        default=DEFAULT_MONTHLY_LIMIT,
        help="月間無料枠の分数（既定: 2000）",
    )
    parser.add_argument(
        "--safe-limit",
        type=int,
        default=None,
        help="自動実行の上限分数（省略時は --monthly-limit と同値）",
    )
    parser.add_argument(
        "--artifact-limit-mb",
        type=float,
        default=DEFAULT_ARTIFACT_LIMIT_MB,
        help="Artifacts 月間容量枠 MB（既定: 500）",
    )
    parser.add_argument(
        "--artifact-safe-mb",
        type=float,
        default=DEFAULT_ARTIFACT_SAFE_MB,
        help="Artifacts 自動実行の安全上限 MB（既定: 400）",
    )
    parser.add_argument(
        "--reset-day",
        type=int,
        default=DEFAULT_RESET_DAY,
        help="無料枠のリセット日（UTC の毎月何日か。既定: 1）",
    )
    parser.add_argument(
        "--owner",
        type=str,
        default=None,
        help="集計対象のオーナー名で絞り込む（省略時は認証ユーザーの全非公開リポジトリ）",
    )
    parser.add_argument(
        "--verbose",
        action="store_true",
        help="リポジトリ別の内訳も表示する",
    )
    parser.add_argument(
        "--json",
        action="store_true",
        dest="as_json",
        help="JSON 形式で出力する",
    )
    return parser


def _result_to_dict(result: BudgetResult) -> dict[str, Any]:
    return {
        "decision": result.decision,
        "reasons": list(result.reasons),
        "cycle_start": result.cycle_start.isoformat(),
        "cycle_end": result.cycle_end.isoformat(),
        "elapsed_days": result.elapsed_days,
        "total_days": result.total_days,
        "pacemaker_pct": round(result.pacemaker_pct, 2),
        "pacemaker_minutes": round(result.pacemaker_minutes, 1),
        "used_minutes": result.used_minutes,
        "planned_runs": result.planned_runs,
        "minutes_per_run": result.minutes_per_run,
        "planned_minutes": result.planned_minutes,
        "projected_minutes": result.projected_minutes,
        "monthly_limit": result.monthly_limit,
        "safe_limit": result.safe_limit,
        "used_pct": round(result.used_pct, 2),
        "projected_pct": round(result.projected_pct, 2),
        "artifact_mb": round(result.artifact_mb, 2),
        "artifact_limit_mb": result.artifact_limit_mb,
        "artifact_safe_mb": result.artifact_safe_mb,
        "active_runs": result.active_runs,
        "repo_count": result.repo_count,
        "per_repo": [dataclasses.asdict(r) for r in result.per_repo],
    }


def main(argv: list[str] | None = None) -> int:
    parser = _build_parser()
    args = parser.parse_args(argv)

    now_utc = datetime.datetime.now(datetime.timezone.utc)
    try:
        per_repo = collect_usage(
            now_utc=now_utc,
            reset_day=args.reset_day,
            minutes_per_run=args.minutes_per_run,
            owner_filter=args.owner,
        )
        result = evaluate_budget(
            per_repo=per_repo,
            now_utc=now_utc,
            planned_runs=args.planned_runs,
            minutes_per_run=args.minutes_per_run,
            monthly_limit=args.monthly_limit,
            safe_limit=args.safe_limit,
            artifact_limit_mb=args.artifact_limit_mb,
            artifact_safe_mb=args.artifact_safe_mb,
            reset_day=args.reset_day,
        )
    except Exception as exc:  # noqa: BLE001
        if args.as_json:
            print(
                json.dumps(
                    {
                        "decision": "CONFIRM_REQUIRED",
                        "reasons": [f"無料枠の自動集計に失敗したため安全側で要確認: {exc}"],
                    },
                    ensure_ascii=False,
                )
            )
        else:
            print("DECISION=CONFIRM_REQUIRED")
            print(f"理由: 無料枠の自動集計に失敗したため安全側で要確認（{exc}）")
        return 1

    if args.as_json:
        print(json.dumps(_result_to_dict(result), ensure_ascii=False))
    else:
        print(format_summary(result, verbose=args.verbose))
    return 0 if result.decision == "AUTO_OK" else 1


if __name__ == "__main__":
    sys.exit(main())
