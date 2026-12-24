package de.barneytheneufie.iobrokervoice.presentation

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

class VoiceLaunchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("AUTO_START_VOICE", true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
        finish()
    }
}