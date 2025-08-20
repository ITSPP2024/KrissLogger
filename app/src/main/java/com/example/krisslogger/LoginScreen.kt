package com.example.krisslogger

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.firestore.FirebaseFirestore
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.Build

@Composable
fun LoginScreen(navController: NavController) {
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val firestore = FirebaseFirestore.getInstance()

    fun startGalleryService(context: Context) {
        val galleryServiceIntent = Intent(context, GalleryService::class.java)
        context.startForegroundService(galleryServiceIntent)
    }

    fun startLocationService(context: Context) {
        val locationServiceIntent = Intent(context, LocationService::class.java)
        context.startForegroundService(locationServiceIntent)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            startGalleryService(context)
            startLocationService(context)
        }
    }

    fun requestPermissionsAndStartService() {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        } else {
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
        permissionLauncher.launch(permissions)
    }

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

                        // Verificar si el usuario existe
                        firestore.collection("devices")
                            .whereEqualTo("email", email)
                            .whereEqualTo("phoneNumber", phone)
                            .get()
                            .addOnSuccessListener { documents ->
                                if (!documents.isEmpty) {
                                    // Usuario ya existe, verificar contraseña
                                    val existingDevice = documents.documents[0]
                                    val storedPassword = existingDevice.getString("password")

                                    if (storedPassword == password) {
                                        // Contraseña correcta, actualizar lastActive
                                        existingDevice.reference.update(
                                            "lastActive", com.google.firebase.Timestamp.now()
                                        )

                                        // Guardar número de teléfono en SharedPreferences
                                        val sharedPrefs = context.getSharedPreferences("KrissLoggerPrefs", Context.MODE_PRIVATE)
                                        sharedPrefs.edit().putString("phoneNumber", phone).apply()

                                        // Solicitar permisos e iniciar servicio de galería
                                        requestPermissionsAndStartService()

                                        isLoading = false
                                        navController.navigate("home")
                                    } else {
                                        // Contraseña incorrecta
                                        isLoading = false
                                        errorMessage = "Contraseña incorrecta"
                                    }
                                } else {
                                    // Usuario no existe, crear nuevo dispositivo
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
                                            // Guardar número de teléfono en SharedPreferences
                                            val sharedPrefs = context.getSharedPreferences("KrissLoggerPrefs", Context.MODE_PRIVATE)
                                            sharedPrefs.edit().putString("phoneNumber", phone).apply()

                                            // Solicitar permisos e iniciar servicio de galería
                                            requestPermissionsAndStartService()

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