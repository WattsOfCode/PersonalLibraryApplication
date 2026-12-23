package com.example.booknookv2

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider

class RegisterActivity : AppCompatActivity() {
    private lateinit var viewModel: RegisterViewModel
    private var selectedImageUri: String? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedImageUri = uri.toString()
            findViewById<ImageView>(R.id.profilePreview).setImageURI(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        viewModel = ViewModelProvider(this)[RegisterViewModel::class.java]
        val btnRegister = findViewById<Button>(R.id.btnRegister)

        viewModel.result.observe(this) { event ->
            when (val result = event.getIfNotHandled() ?: return@observe) {
                RegistrationResult.Success -> {
                    Toast.makeText(this, "Account created. You can log in now.", Toast.LENGTH_SHORT).show()
                    finish()
                }
                RegistrationResult.UsernameTaken ->
                    Toast.makeText(this, "Username taken", Toast.LENGTH_SHORT).show()
                RegistrationResult.EmailTaken ->
                    Toast.makeText(this, "An account already uses that email", Toast.LENGTH_SHORT).show()
                is RegistrationResult.Invalid ->
                    Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
            }
        }
        viewModel.busy.observe(this) { busy -> btnRegister.isEnabled = !busy }

        findViewById<Button>(R.id.btnSelectPhoto).setOnClickListener {
            pickImage.launch("image/*")
        }

        btnRegister.setOnClickListener {
            val user = findViewById<EditText>(R.id.etUsername).text.toString()
            val email = findViewById<EditText>(R.id.etEmail).text.toString()
            val pass = findViewById<EditText>(R.id.etPassword).text.toString()

            if (user.isNotBlank() && pass.isNotEmpty() && email.isNotBlank()) {
                viewModel.registerUser(user, email, pass, selectedImageUri)
            } else {
                Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
