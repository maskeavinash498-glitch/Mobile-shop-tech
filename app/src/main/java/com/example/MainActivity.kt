package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    NotificationHelper.ensureChannel(this)
    setContent { MyApplicationTheme { AppNavigation() } }
  }
}

@Composable
fun AppNavigation() {
  val context = LocalContext.current
  val isFirebaseConfigured = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
  if (!isFirebaseConfigured) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          modifier = Modifier.widthIn(max = 460.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Gourinandan Mobile Shop",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
          )
          Text(
            text =
              "Firebase कॉन्फिगरेशन (google-services.json) या APK मध्ये जोडलेले नाही. कृपया GitHub Secrets मध्ये GOOGLE_SERVICES_JSON जोडून APK पुन्हा तयार करा.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
    return
  }

  val auth = Firebase.auth
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  var savedLanguage by remember { mutableStateOf(loadSavedLanguage(context)) }

  val user = currentUser
  if (user == null) {
    AuthScreen(
      initialLanguage = savedLanguage,
      onLanguageChange = { lang ->
        savedLanguage = lang
        saveSelectedLanguage(context, lang)
      },
      onAuthSuccess = {},
    )
  } else {
    val uid = user.uid
    val isOwner = user.email?.equals(OWNER_EMAIL, ignoreCase = true) == true
    key(uid) {
      val offerViewModel: OfferViewModel =
        viewModel(
          key = uid,
          factory =
            viewModelFactory {
              initializer {
                val app =
                  checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                  }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                OfferViewModel(
                  repository = OfferRepository(db),
                  deviceBridge = DeviceOfferBridge(app),
                  currentUserId = uid,
                  isOwner = isOwner,
                )
              }
            },
        )
      GourinandanOfferScreen(viewModel = offerViewModel, userEmail = user.email)
    }
  }
}
