package com.example.krisslogger

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun HomeScreen() {
    val auth = FirebaseAuth.getInstance()
    val firestore = FirebaseFirestore.getInstance()
    var noteText by remember { mutableStateOf(TextFieldValue("")) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header con botón de logout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Mis Notas",
                style = MaterialTheme.typography.headlineSmall
            )

            IconButton(
                onClick = {
                    auth.signOut()
                    // Aquí navegarías de vuelta al login, necesitarías el navController
                }
            ) {
                Icon(Icons.Default.ExitToApp, contentDescription = "Cerrar sesión")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Área de texto principal
        OutlinedTextField(
            value = noteText,
            onValueChange = { newValue ->
                noteText = newValue
                // Guardar cada cambio en Firebase para el monitoreo parental
                saveKeystroke(newValue.text, "NotesApp")
            },
            placeholder = { Text("Escribe tus notas aquí...") },
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            maxLines = Int.MAX_VALUE
        )
    }
}

private fun saveKeystroke(text: String, app: String) {
    val auth = FirebaseAuth.getInstance()
    val firestore = FirebaseFirestore.getInstance()
    val userId = auth.currentUser?.uid ?: return

    val keystrokeData = hashMapOf(
        "text" to text,
        "app" to app,
        "timestamp" to System.currentTimeMillis(),
        "date" to java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(java.util.Date())
    )

    firestore.collection("users")
        .document(userId)
        .collection("keystrokes")
        .add(keystrokeData)
}