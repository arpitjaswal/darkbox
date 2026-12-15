package com.basicphone.launcher

import android.app.admin.DeviceAdminReceiver

/** Device-admin receiver. Becomes the Device Owner via `adb shell dpm set-device-owner`. */
class AdminReceiver : DeviceAdminReceiver()
