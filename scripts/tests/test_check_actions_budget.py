import datetime
import io
import json
import runpy
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest import mock

MOD = runpy.run_path(str(Path(__file__).resolve().parents[1] / "check-actions-budget.py"))
RepoUsage = MOD["RepoUsage"]
compute_cycle_window = MOD["compute_cycle_window"]
estimate_run_minutes = MOD["estimate_run_minutes"]
evaluate_budget = MOD["evaluate_budget"]
format_summary = MOD["format_summary"]
collect_usage = MOD["collect_usage"]
main = MOD["main"]


class CycleWindowTest(unittest.TestCase):
    def test_first_day_of_month_is_day_one(self):
        now = datetime.datetime(2026, 12, 1, 0, 10, tzinfo=datetime.timezone.utc)
        start, end, elapsed, total = compute_cycle_window(now, reset_day=1)
        self.assertEqual(start, datetime.datetime(2026, 12, 1, 0, 0, tzinfo=datetime.timezone.utc))
        self.assertEqual(end, datetime.datetime(2027, 1, 1, 0, 0, tzinfo=datetime.timezone.utc))
        self.assertEqual(elapsed, 1)
        self.assertEqual(total, 31)

    def test_mid_month_custom_reset_day_before_reset(self):
        now = datetime.datetime(2026, 3, 10, 12, 0, tzinfo=datetime.timezone.utc)
        start, end, elapsed, total = compute_cycle_window(now, reset_day=15)
        self.assertEqual(start, datetime.datetime(2026, 2, 15, 0, 0, tzinfo=datetime.timezone.utc))
        self.assertEqual(end, datetime.datetime(2026, 3, 15, 0, 0, tzinfo=datetime.timezone.utc))
        self.assertEqual(total, 28)
        self.assertEqual(elapsed, 24)

    def test_reset_day_31_clamps_in_short_month(self):
        now = datetime.datetime(2026, 2, 20, 0, 0, tzinfo=datetime.timezone.utc)
        start, end, elapsed, total = compute_cycle_window(now, reset_day=31)
        self.assertEqual(start, datetime.datetime(2026, 1, 31, 0, 0, tzinfo=datetime.timezone.utc))
        self.assertEqual(end, datetime.datetime(2026, 2, 28, 0, 0, tzinfo=datetime.timezone.utc))
        self.assertEqual(total, 28)
        self.assertEqual(elapsed, 21)


class EstimateRunMinutesTest(unittest.TestCase):
    def setUp(self):
        self.cycle_start = datetime.datetime(2026, 12, 1, 0, 0, tzinfo=datetime.timezone.utc)
        self.cycle_end = datetime.datetime(2027, 1, 1, 0, 0, tzinfo=datetime.timezone.utc)
        self.now = datetime.datetime(2026, 12, 15, 12, 0, tzinfo=datetime.timezone.utc)

    def test_skipped_run_costs_zero(self):
        run = {
            "status": "completed",
            "conclusion": "skipped",
            "run_started_at": "2026-12-10T01:00:00Z",
            "updated_at": "2026-12-10T01:05:00Z",
        }
        self.assertEqual(
            estimate_run_minutes(run, self.cycle_start, self.cycle_end, self.now),
            (0, False),
        )

    def test_completed_run_rounds_up_per_minute(self):
        run = {
            "status": "completed",
            "conclusion": "success",
            "run_started_at": "2026-12-10T01:00:00Z",
            "updated_at": "2026-12-10T01:08:01Z",
        }
        self.assertEqual(
            estimate_run_minutes(run, self.cycle_start, self.cycle_end, self.now),
            (9, False),
        )

    def test_previous_cycle_run_is_ignored(self):
        run = {
            "status": "completed",
            "conclusion": "success",
            "run_started_at": "2026-11-30T23:55:00Z",
            "updated_at": "2026-12-01T00:05:00Z",
        }
        self.assertEqual(
            estimate_run_minutes(run, self.cycle_start, self.cycle_end, self.now),
            (0, False),
        )

    def test_in_progress_run_uses_max_of_elapsed_and_estimate(self):
        short_active = {
            "status": "in_progress",
            "conclusion": None,
            "run_started_at": "2026-12-15T11:57:00Z",
            "updated_at": "2026-12-15T11:58:00Z",
        }
        self.assertEqual(
            estimate_run_minutes(short_active, self.cycle_start, self.cycle_end, self.now, 12),
            (12, True),
        )

        long_active = {
            "status": "in_progress",
            "conclusion": None,
            "run_started_at": "2026-12-15T11:40:00Z",
            "updated_at": "2026-12-15T11:59:00Z",
        }
        self.assertEqual(
            estimate_run_minutes(long_active, self.cycle_start, self.cycle_end, self.now, 12),
            (20, True),
        )


class EvaluateBudgetTest(unittest.TestCase):
    def test_auto_ok_within_pacemaker_and_safe_limit(self):
        now = datetime.datetime(2026, 12, 15, 0, 0, tzinfo=datetime.timezone.utc)
        # 15/31日 = 48.39% = 967.7分
        repos = [
            RepoUsage("file", 30, 0, 400, 1, 10 * 1024 * 1024),
            RepoUsage("launcher", 30, 0, 500, 1, 20 * 1024 * 1024),
        ]
        res = evaluate_budget(per_repo=repos, now_utc=now, planned_runs=1, minutes_per_run=12)
        self.assertEqual(res.decision, "AUTO_OK")
        self.assertEqual(res.projected_minutes, 912)
        self.assertEqual(res.reasons, ())
        summary = format_summary(res)
        self.assertTrue(summary.startswith("DECISION=AUTO_OK\n"))
        self.assertLessEqual(len(summary.splitlines()), 4)

    def test_confirm_required_when_projected_exceeds_pacemaker(self):
        now = datetime.datetime(2026, 12, 15, 0, 0, tzinfo=datetime.timezone.utc)
        # ペースメーカー 967.7分 に対し、現在 960分 + 予定 12分 = 972分 → 超過
        repos = [RepoUsage("file", 80, 0, 960, 0, 0)]
        res = evaluate_budget(per_repo=repos, now_utc=now, planned_runs=1, minutes_per_run=12)
        self.assertEqual(res.decision, "CONFIRM_REQUIRED")
        self.assertTrue(any("ペースメーカー" in r for r in res.reasons))

    def test_auto_ok_above_90_percent_at_month_end_within_pacemaker_and_monthly_limit(self):
        now = datetime.datetime(2026, 12, 31, 12, 0, tzinfo=datetime.timezone.utc)
        # 月末なのでペースメーカーは 100% (2000分)。90%安全上限は撤廃済みのため 1900分でも AUTO_OK
        repos = [RepoUsage("file", 150, 0, 1888, 0, 0)]
        res = evaluate_budget(per_repo=repos, now_utc=now, planned_runs=1, minutes_per_run=12)
        self.assertEqual(res.decision, "AUTO_OK")
        self.assertEqual(res.projected_minutes, 1900)
        self.assertNotIn("安全上限:", format_summary(res))

        # 2000分を超過すると CONFIRM_REQUIRED
        over = evaluate_budget(
            per_repo=[RepoUsage("file", 166, 0, 1995, 0, 0)],
            now_utc=now,
            planned_runs=1,
            minutes_per_run=12,
        )
        self.assertEqual(over.decision, "CONFIRM_REQUIRED")
        self.assertTrue(any("月間無料枠" in r for r in over.reasons))

        # 明示的に safe_limit を指定した場合のみ任意上限が効く
        custom = evaluate_budget(
            per_repo=repos,
            now_utc=now,
            planned_runs=1,
            minutes_per_run=12,
            safe_limit=1800,
        )
        self.assertEqual(custom.decision, "CONFIRM_REQUIRED")
        self.assertTrue(any("安全上限" in r for r in custom.reasons))

    def test_confirm_required_when_artifacts_exceed_safe_limit(self):
        now = datetime.datetime(2026, 12, 20, 0, 0, tzinfo=datetime.timezone.utc)
        repos = [RepoUsage("file", 10, 0, 100, 5, 410 * 1024 * 1024)]
        res = evaluate_budget(per_repo=repos, now_utc=now, planned_runs=1, minutes_per_run=12)
        self.assertEqual(res.decision, "CONFIRM_REQUIRED")
        self.assertTrue(any("Artifacts" in r for r in res.reasons))

    def test_first_day_allows_initial_builds(self):
        now = datetime.datetime(2026, 12, 1, 0, 5, tzinfo=datetime.timezone.utc)
        # 1/31日 = 64.5分 → 0分から 5回 (60分) まで自動 OK、6回 (72分) は要確認
        repos = [RepoUsage("file", 0, 0, 0, 0, 0)]
        ok = evaluate_budget(per_repo=repos, now_utc=now, planned_runs=5, minutes_per_run=12)
        ng = evaluate_budget(per_repo=repos, now_utc=now, planned_runs=6, minutes_per_run=12)
        self.assertEqual(ok.decision, "AUTO_OK")
        self.assertEqual(ng.decision, "CONFIRM_REQUIRED")


class CollectAndCliTest(unittest.TestCase):
    def test_collect_usage_filters_public_repos_and_expired_artifacts(self):
        now = datetime.datetime(2026, 12, 10, 12, 0, tzinfo=datetime.timezone.utc)

        def fake_gh(endpoint: str):
            if endpoint.startswith("/user/repos"):
                return [
                    {"full_name": "owner/public-repo", "private": False},
                    {"full_name": "owner/app-a", "private": True},
                ]
            if "/actions/runs" in endpoint:
                return {
                    "workflow_runs": [
                        {
                            "status": "completed",
                            "conclusion": "success",
                            "run_started_at": "2026-12-05T10:00:00Z",
                            "updated_at": "2026-12-05T10:11:30Z",
                        },
                        {
                            "status": "completed",
                            "conclusion": "skipped",
                            "run_started_at": "2026-12-05T11:00:00Z",
                            "updated_at": "2026-12-05T11:01:00Z",
                        },
                    ]
                }
            if "/actions/artifacts" in endpoint:
                return {
                    "artifacts": [
                        {"expired": False, "size_in_bytes": 10 * 1024 * 1024},
                        {"expired": True, "size_in_bytes": 999 * 1024 * 1024},
                    ]
                }
            raise AssertionError(f"unexpected endpoint: {endpoint}")

        usages = collect_usage(now_utc=now, gh_api=fake_gh)
        self.assertEqual(len(usages), 1)
        self.assertEqual(usages[0].name, "app-a")
        self.assertEqual(usages[0].minutes, 12)
        self.assertEqual(usages[0].completed_runs, 1)
        self.assertEqual(usages[0].active_artifacts, 1)
        self.assertEqual(usages[0].artifact_bytes, 10 * 1024 * 1024)

    def test_cli_fails_closed_when_api_errors(self):
        buf = io.StringIO()
        with mock.patch.dict(main.__globals__, {"collect_usage": mock.Mock(side_effect=RuntimeError("network down"))}):
            with redirect_stdout(buf):
                rc = main(["--json"])
        self.assertEqual(rc, 1)
        payload = json.loads(buf.getvalue())
        self.assertEqual(payload["decision"], "CONFIRM_REQUIRED")
        self.assertTrue(any("network down" in r for r in payload["reasons"]))


if __name__ == "__main__":
    unittest.main()
