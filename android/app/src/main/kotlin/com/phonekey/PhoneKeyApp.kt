package com.phonekey

import android.app.Application
import com.phonekey.hid.HidDeviceController
import com.phonekey.hid.KeySender
import com.phonekey.hid.MouseSender
import com.phonekey.ui.KeyFeedback

class PhoneKeyApp : Application() {
    lateinit var hid: HidDeviceController
        private set
    lateinit var sender: KeySender
        private set
    lateinit var mouse: MouseSender
        private set
    lateinit var feedback: KeyFeedback
        private set

    override fun onCreate() {
        super.onCreate()
        hid = HidDeviceController(this)
        sender = KeySender(hid)
        mouse = MouseSender(hid)
        feedback = KeyFeedback(this)
    }
}
