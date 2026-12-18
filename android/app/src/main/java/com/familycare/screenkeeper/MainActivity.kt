package com.familycare.screenkeeper

import android.Manifest
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.widget.CompoundButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.familycare.screenkeeper.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val notifPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.wechatSender.setText(Prefs.wechatSender(this))
        binding.serverUrl.setText(Prefs.serverUrl(this))
        binding.token.setText(Prefs.token(this))
        binding.deviceName.setText(Prefs.deviceName(this).ifEmpty { Build.MODEL })

        binding.btnAdmin.setOnClickListener { requestDeviceAdmin() }
        binding.btnWriteSettings.setOnClickListener { requestWriteSettings() }
        binding.btnBattery.setOnClickListener { requestIgnoreBattery() }
        binding.btnNotification.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        binding.btnVivoSettings.setOnClickListener { openVivoBackgroundSettings() }
        binding.btnSaveWechat.setOnClickListener {
            val sender = binding.wechatSender.text?.toString()?.trim().orEmpty()
            Prefs.setWechatSender(this, sender)
            binding.wechatSender.setText(sender)
            Toast.makeText(this, "已保存微信设置", Toast.LENGTH_SHORT).show()
            refreshStatus()
        }
        binding.btnStart.setOnClickListener { saveAndStart() }
        binding.btnStop.setOnClickListener {
            Prefs.setUserStopped(this, true)
            PollingService.stop(this)
            Toast.makeText(this, "已停止", Toast.LENGTH_SHORT).show()
            refreshStatus()
        }
        binding.btnTestLock.setOnClickListener {
            if (LockController.lockNow(this)) {
                Toast.makeText(this, "已息屏", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "请先开启设备管理员", Toast.LENGTH_SHORT).show()
            }
        }

        maybeRequestNotifications()
    }

    override fun onResume() {
        super.onResume()
        syncLockBehaviorSwitches()
        if (isNotificationAccessEnabled()) {
            WeChatNotificationService.rebind(this)
        }
        if (PollingService.shouldRun(this)) {
            try {
                PollingService.start(this)
            } catch (e: Exception) {
                Log.w(TAG, "failed to start PollingService on resume: ${e.message}")
            }
        } else {
            PollingService.stop(this)
        }
        refreshStatus()
    }

    private fun syncLockBehaviorSwitches() {
        binding.switchPauseMedia.setOnCheckedChangeListener(null)
        binding.switchMute.setOnCheckedChangeListener(null)
        binding.switchPauseMedia.isChecked = Prefs.pauseMediaOnLock(this)
        binding.switchMute.isChecked = Prefs.muteOnLock(this)
        val listener = CompoundButton.OnCheckedChangeListener { _, _ ->
            Prefs.setLockBehavior(
                this,
                binding.switchPauseMedia.isChecked,
                binding.switchMute.isChecked,
            )
        }
        binding.switchPauseMedia.setOnCheckedChangeListener(listener)
        binding.switchMute.setOnCheckedChangeListener(listener)
    }

    private fun saveAndStart() {
        val url = binding.serverUrl.text?.toString()?.trim().orEmpty()
        val token = binding.token.text?.toString().orEmpty()
        val name = binding.deviceName.text?.toString()?.trim().orEmpty()

        if (url.isEmpty() && token.isEmpty()) {
            Prefs.setUserStopped(this, false)
            if (WeChatNotificationService.isEnabled(this)) {
                if (Prefs.isConfigured(this)) {
                    Prefs.saveConfig(this, "", "", name.ifEmpty { Build.MODEL })
                    PollingService.stop(this)
                }
                PollingService.start(this)
                Toast.makeText(this, "已启动后台常驻（仅微信触发）", Toast.LENGTH_SHORT).show()
                refreshStatus()
            } else {
                Toast.makeText(this, "请先开启 ④ 微信通知触发，或填写服务器地址和访问口令", Toast.LENGTH_LONG).show()
            }
            return
        }
        if (url.isEmpty() || token.isEmpty()) {
            Toast.makeText(this, "请填写服务器地址和访问口令", Toast.LENGTH_SHORT).show()
            return
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            Toast.makeText(this, "服务器地址需以 http:// 或 https:// 开头", Toast.LENGTH_LONG).show()
            return
        }

        Prefs.saveConfig(this, url, token, name.ifEmpty { Build.MODEL })
        Prefs.setUserStopped(this, false)
        PollingService.start(this)
        Toast.makeText(this, "已启动后台服务", Toast.LENGTH_SHORT).show()
        refreshStatus()
    }

    private fun requestDeviceAdmin() {
        if (LockController.isAdminActive(this)) {
            Toast.makeText(this, "设备管理员已开启", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, LockController.adminComponent(this@MainActivity))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "开启后本应用才能远程关闭屏幕（息屏）。",
            )
        }
        startActivity(intent)
    }

    @SuppressLint("InlinedApi")
    private fun requestWriteSettings() {
        if (LockController.canWriteSettings(this)) {
            Toast.makeText(this, "已可修改系统设置", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:$packageName"),
        )
        startActivity(intent)
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBattery() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "电池优化已关闭", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName"),
        )
        startActivity(intent)
    }

    private fun openVivoBackgroundSettings() {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                ),
            ),
            Intent().setComponent(
                ComponentName(
                    "com.iqoo.secure",
                    "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
                ),
            ),
            Intent().setComponent(
                ComponentName(
                    "com.iqoo.secure",
                    "com.iqoo.secure.MainActivity",
                ),
            ),
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName"),
            ),
        )
        for (intent in candidates) {
            try {
                startActivity(intent)
                Toast.makeText(
                    this,
                    "请允许「息屏管家」自启动和后台高耗电，并在最近任务里锁定它",
                    Toast.LENGTH_LONG,
                ).show()
                return
            } catch (_: Exception) {
                // Try next fallback
            }
        }
    }

    private fun maybeRequestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun refreshStatus() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        fun mark(ok: Boolean) = if (ok) "✓" else "✗"
        val sb = StringBuilder()
        sb.appendLine("设备 ID: ${Prefs.deviceId(this)}")
        sb.appendLine("后台常驻: ${if (Prefs.isRunning(this)) "运行中" else "已停止"}")
        sb.appendLine("${mark(LockController.isAdminActive(this))} 设备管理员（息屏）")
        sb.appendLine("${mark(LockController.canWriteSettings(this))} 修改系统设置（亮度）")
        sb.appendLine("${mark(pm.isIgnoringBatteryOptimizations(packageName))} 已忽略电池优化")
        val sender = Prefs.wechatSender(this)
        val senderLabel = if (sender.isNotEmpty()) "仅限：$sender" else "任何人"
        sb.appendLine("${mark(isNotificationAccessEnabled())} 微信通知触发（$senderLabel）")
        binding.status.text = sb.toString().trim()
    }

    private fun isNotificationAccessEnabled(): Boolean =
        WeChatNotificationService.isEnabled(this)

    companion object {
        private const val TAG = "MainActivity"
    }
}
