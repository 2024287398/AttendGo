package com.example.ict602_project;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ict602_project.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.FirebaseDatabase;

public class SignUpActivity extends AppCompatActivity {

    EditText etName, etStudentId, etEmail, etPassword, etConfirm;
    Button btnSignUp;
    TextView tvLogin;
    ProgressBar progressBar;

    FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_sign_up);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Firebase Authentication
        mAuth = FirebaseAuth.getInstance();

        // Get views from XML
        etName = findViewById(R.id.etName);
        etStudentId = findViewById(R.id.etStudentId);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirm = findViewById(R.id.etConfirm);
        btnSignUp = findViewById(R.id.btnSignUp);
        tvLogin = findViewById(R.id.tvLogin);
        progressBar = findViewById(R.id.progressBar);

        btnSignUp.setOnClickListener(v -> registerUser());

        // Go back to Login screen
        tvLogin.setOnClickListener(v -> finish());
    }

    private void registerUser() {
        String name = etName.getText().toString().trim();
        String studentId = etStudentId.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirm = etConfirm.getText().toString();

        // ---- Check the inputs ----
        if (TextUtils.isEmpty(name)) {
            etName.setError("Please enter your name");
            etName.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(studentId)) {
            etStudentId.setError("Please enter your student ID");
            etStudentId.requestFocus();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Please enter a valid email");
            etEmail.requestFocus();
            return;
        }
        if (password.length() < 6) {
            etPassword.setError("Password must be at least 6 characters");
            etPassword.requestFocus();
            return;
        }
        if (!password.equals(confirm)) {
            etConfirm.setError("Passwords do not match");
            etConfirm.requestFocus();
            return;
        }

        setLoading(true);

        // ---- 1. Create the account in Firebase Authentication ----
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        String uid = mAuth.getCurrentUser().getUid();

                        // ---- 2. Save the profile in Realtime Database: users/{uid} ----
                        // Every new account is a student
                        User user = new User(uid, name, studentId, email, Constants.ROLE_STUDENT);

                        FirebaseDatabase.getInstance()
                                .getReference(Constants.DB_USERS)
                                .child(uid)
                                .setValue(user)
                                .addOnCompleteListener(saveTask -> {
                                    setLoading(false);
                                    if (saveTask.isSuccessful()) {
                                        Toast.makeText(this, "Account created!", Toast.LENGTH_SHORT).show();
                                        openStudentHome();
                                    } else {
                                        Toast.makeText(this, "Could not save profile: "
                                                + saveTask.getException().getMessage(), Toast.LENGTH_LONG).show();
                                    }
                                });
                    } else {
                        setLoading(false);
                        Toast.makeText(this, "Sign up failed: "
                                + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void openStudentHome() {
        Intent intent = new Intent(this, StudentHomeActivity.class);
        // Clear previous screens so Back doesn't return to Sign up / Login
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSignUp.setEnabled(!loading);
    }
}