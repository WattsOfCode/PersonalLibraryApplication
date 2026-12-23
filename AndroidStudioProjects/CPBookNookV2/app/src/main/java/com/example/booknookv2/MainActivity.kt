package com.example.booknookv2

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Install the splash screen before calling super.onCreate()
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)

        var checking = true
        splash.setKeepOnScreenCondition { checking }

        lifecycleScope.launch {
            // A saved session counts only if its user still exists in the database.
            val savedId = UserSession.currentUserId
            val user = if (savedId > 0) {
                (application as BookNookApplication).userRepository.getUserById(savedId)
            } else null

            if (user != null) {
                UserSession.restore(user)
                startActivity(Intent(this@MainActivity, DashboardActivity::class.java))
            } else {
                if (savedId > 0) UserSession.forget()
                startActivity(Intent(this@MainActivity, LoginActivity::class.java))
            }
            checking = false
            finish()
        }
    }
}
