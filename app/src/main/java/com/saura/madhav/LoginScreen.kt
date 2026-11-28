package com.saura.madhav

import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.saura.madhav.ui.theme.*

@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val auth = FirebaseAuth.getInstance()
    val focusManager = LocalFocusManager.current
    var isSignUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }

    fun submit() {
        message = ""
        isError = false
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty()) {
            message = "Please enter your email."
            isError = true
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            message = "Please enter a valid email address."
            isError = true
            return
        }
        if (password.isEmpty()) {
            message = "Please enter your password."
            isError = true
            return
        }
        if (password.length < 6) {
            message = "Password must be at least 6 characters."
            isError = true
            return
        }
        if (isSignUp && confirmPassword != password) {
            message = "Passwords do not match."
            isError = true
            return
        }

        focusManager.clearFocus()
        loading = true
        if (isSignUp) {
            auth.createUserWithEmailAndPassword(trimmedEmail, password)
                .addOnSuccessListener {
                    loading = false
                    onLoggedIn()
                }
                .addOnFailureListener {
                    loading = false
                    message = it.localizedMessage ?: "Account creation failed."
                    isError = true
                }
        } else {
            auth.signInWithEmailAndPassword(trimmedEmail, password)
                .addOnSuccessListener {
                    loading = false
                    onLoggedIn()
                }
                .addOnFailureListener {
                    loading = false
                    message = it.localizedMessage ?: "Login failed. Check email & password."
                    isError = true
                }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MadhavBackground, MadhavSurface))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height(30.dp))

            // Madhav Animated Logo
            MadhavIconImage(
                modifier = Modifier.size(72.dp),
                contentDescription = "Madhav Logo"
            )

            Spacer(Modifier.height(14.dp))

            Text(
                "MADHAV",
                color = MadhavGold,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Text(
                "B.Tech Math Solver & English Grammar Coach",
                color = MadhavTextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(28.dp))

            // Mode Selector Tabs (Sign In / Create Account)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MadhavSurface, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            if (!isSignUp) MadhavGold else Color.Transparent,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            isSignUp = false
                            message = ""
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Sign In",
                        color = if (!isSignUp) MadhavDark else MadhavTextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            if (isSignUp) MadhavGold else Color.Transparent,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            isSignUp = true
                            message = ""
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Create Account",
                        color = if (isSignUp) MadhavDark else MadhavTextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Email Field
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    if (message.isNotEmpty()) message = ""
                },
                label = { Text("Email Address", color = MadhavTextSecondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = MadhavGold,
                    unfocusedBorderColor = MadhavGoldDark,
                    cursorColor = MadhavGold
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            // Password Field
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    if (message.isNotEmpty()) message = ""
                },
                label = { Text("Password (min 6 characters)", color = MadhavTextSecondary) },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = if (isSignUp) ImeAction.Next else ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (!isSignUp) submit() }
                ),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Text(
                            if (passwordVisible) "👁️" else "🔒",
                            fontSize = 16.sp
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = MadhavGold,
                    unfocusedBorderColor = MadhavGoldDark,
                    cursorColor = MadhavGold
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (isSignUp) {
                Spacer(Modifier.height(12.dp))

                // Confirm Password Field
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        if (message.isNotEmpty()) message = ""
                    },
                    label = { Text("Confirm Password", color = MadhavTextSecondary) },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submit() }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = MadhavGold,
                        unfocusedBorderColor = MadhavGoldDark,
                        cursorColor = MadhavGold
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Error or feedback banner
            if (message.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isError) Color(0x33D32F2F) else Color(0x33E6AF2E)
                    )
                ) {
                    Text(
                        text = message,
                        color = if (isError) Color(0xFFFF8A80) else MadhavGoldLight,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Primary Action Button (Always clickable with instant validation feedback)
            Button(
                onClick = { submit() },
                enabled = !loading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MadhavGold,
                    contentColor = MadhavDark
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        color = MadhavDark,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Text(
                        if (isSignUp) "Create Account" else "Sign In",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Mode Toggle Bottom Button
            TextButton(
                onClick = {
                    isSignUp = !isSignUp
                    message = ""
                    confirmPassword = ""
                }
            ) {
                Text(
                    text = if (isSignUp) "Already have an account? Sign In" else "Don't have an account? Create one",
                    color = MadhavTextSecondary,
                    fontSize = 14.sp
                )
            }

            Spacer(Modifier.height(30.dp))
        }
    }
}
