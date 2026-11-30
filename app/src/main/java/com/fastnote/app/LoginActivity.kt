package com.fastnote.app

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private var isSignUp = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()

        val etEmail = findViewById<TextInputEditText>(R.id.etEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etPassword)
        val btnLogin = findViewById<MaterialButton>(R.id.btnLogin)
        val tvSwitchAuth = findViewById<TextView>(R.id.tvSwitchAuth)
        val tvHeaderTitle = findViewById<TextView>(R.id.tvHeaderTitle)
        val btnThemeToggle = findViewById<MaterialButton>(R.id.btnThemeToggle)

        btnThemeToggle.text = if (ThemeHelper.isDarkMode(this)) "Light Mode" else "Dark Mode"
        btnThemeToggle.setOnClickListener {
            ThemeHelper.toggleTheme(this)
        }

        tvSwitchAuth.setOnClickListener {
            isSignUp = !isSignUp
            if (isSignUp) {
                tvHeaderTitle.text = "Create Your Account"
                btnLogin.text = "Sign Up"
                tvSwitchAuth.text = "Already have an account? Log In"
            } else {
                tvHeaderTitle.text = "Sign In to FastNote"
                btnLogin.text = "Log In"
                tvSwitchAuth.text = "Don't have an account? Create one"
            }
        }

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isEmpty()) {
                etEmail.error = "Enter your email address"
                etEmail.requestFocus()
                return@setOnClickListener
            }
            if (password.length < 6) {
                etPassword.error = "Minimum 6 characters required"
                etPassword.requestFocus()
                return@setOnClickListener
            }

            btnLogin.isEnabled = false

            val authTask = if (isSignUp) {
                auth.createUserWithEmailAndPassword(email, password)
            } else {
                auth.signInWithEmailAndPassword(email, password)
            }

            authTask.addOnCompleteListener(this) { task ->
                btnLogin.isEnabled = true
                if (task.isSuccessful) {
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                } else {
                    Toast.makeText(
                        this,
                        task.exception?.localizedMessage ?: "Authentication failed",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }
}