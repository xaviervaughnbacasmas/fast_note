package com.fastnote.app

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.fastnote.app.databinding.ActivityLoginBinding
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var auth: FirebaseAuth
    private var isSignUpMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.loginRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        auth = FirebaseAuth.getInstance()

        binding.tvToggleAuthMode.setOnClickListener {
            isSignUpMode = !isSignUpMode
            updateAuthModeUI()
        }

        binding.btnAuthSubmit.setOnClickListener {
            handleAuthSubmit()
        }
    }

    private fun updateAuthModeUI() {
        if (isSignUpMode) {
            binding.tvAuthHeaderTitle.text = "Create FastNote Account"
            binding.tvAuthHeaderSubtitle.text = "Sign up to save and sync your timed goals"
            binding.btnAuthSubmit.text = "Sign Up"
            binding.tvToggleAuthMode.text = "Already have an account? Log In"
        } else {
            binding.tvAuthHeaderTitle.text = "Sign In to FastNote"
            binding.tvAuthHeaderSubtitle.text = "Access your synced notes & goal alarms"
            binding.btnAuthSubmit.text = "Log In"
            binding.tvToggleAuthMode.text = "Don't have an account? Create one"
        }
    }

    private fun handleAuthSubmit() {
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = "Enter a valid email address"
            return
        }
        if (password.length < 6) {
            binding.etPassword.error = "Password must be at least 6 characters"
            return
        }

        setLoading(true)

        val authTask = if (isSignUpMode) {
            auth.createUserWithEmailAndPassword(email, password)
        } else {
            auth.signInWithEmailAndPassword(email, password)
        }

        authTask.addOnCompleteListener(this) { task ->
            setLoading(false)
            if (task.isSuccessful) {
                Toast.makeText(
                    this,
                    if (isSignUpMode) "Account created!" else "Welcome back!",
                    Toast.LENGTH_SHORT
                ).show()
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

    private fun setLoading(isLoading: Boolean) {
        binding.authProgressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.btnAuthSubmit.isEnabled = !isLoading
        binding.tvToggleAuthMode.isEnabled = !isLoading
    }
}