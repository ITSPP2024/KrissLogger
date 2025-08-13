package com.example.krisslogger

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun LoginScreen(navController: NavController) {
    val firestore = FirebaseFirestore.getInstance()

    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("KrissLogger", style = MaterialTheme.typography.headlineMedium)

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Correo electrónico") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Número de teléfono") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Contraseña") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            Button(
                onClick = {
                    if (email.isNotBlank() && phone.isNotBlank() && password.isNotBlank()) {
                        isLoading = true
                        errorMessage = null

                        // Buscar usuario en la colección devices
                        firestore.collection("devices")
                            .whereEqualTo("email", email)
                            .whereEqualTo("phoneNumber", phone)
                            .whereEqualTo("password", password)
                            .get()
                            .addOnSuccessListener { documents ->
                                if (!documents.isEmpty) {
                                    // Usuario encontrado, actualizar lastActive
                                    val deviceDoc = documents.documents[0]
                                    deviceDoc.reference.update(
                                        "lastActive", com.google.firebase.Timestamp.now()
                                    )

                                    isLoading = false
                                    navController.navigate("home")
                                } else {
                                    // Usuario no encontrado, crear nuevo dispositivo
                                    val newDevice = hashMapOf(
                                        "email" to email,
                                        "phoneNumber" to phone,
                                        "password" to password,
                                        "ownerName" to "Usuario",
                                        "createdAt" to com.google.firebase.Timestamp.now(),
                                        "lastActive" to com.google.firebase.Timestamp.now()
                                    )

                                    firestore.collection("devices")
                                        .add(newDevice)
                                        .addOnSuccessListener {
                                            isLoading = false
                                            navController.navigate("home")
                                        }
                                        .addOnFailureListener { e ->
                                            isLoading = false
                                            errorMessage = "Error al crear dispositivo: ${e.message}"
                                        }
                                }
                            }
                            .addOnFailureListener { e ->
                                isLoading = false
                                errorMessage = "Error al verificar credenciales: ${e.message}"
                            }
                    } else {
                        errorMessage = "Por favor, completa todos los campos"
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text("Iniciar Sesión")
                }
            }
        }
    }
}