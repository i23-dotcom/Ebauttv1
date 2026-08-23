package com.ebauts.tv

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity

/**
 * SplashActivity
 *
 * Landing screen shown on app launch for Ebauts Tv.
 * Shows the logo on a solid brand-blue background for a short delay,
 * then forwards the user to HomeActivity.
 */
class SplashActivity : AppCompatActivity() {

    companion object {
        private const val SPLASH_DELAY_MS = 1800L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, HomeActivity::class.java))
            // Splash should not stay in the back stack
            finish()
        }, SPLASH_DELAY_MS)
    }
}
