# WorkManager がリフレクションで UpdateCheckWorker を生成するため保持
-keep class app.simple.core.updater.UpdateCheckWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
# BroadcastReceiver を保持
-keep class app.simple.core.updater.InstallResultReceiver { *; }
-keep class app.simple.core.updater.UpdateReplacedReceiver { *; }
