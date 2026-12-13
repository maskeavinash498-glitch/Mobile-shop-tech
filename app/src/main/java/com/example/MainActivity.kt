package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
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
    key("standalone") {
      val offerViewModel: OfferViewModel =
        viewModel(
          key = "standalone",
          factory =
            viewModelFactory {
              initializer {
                val app =
                  checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                  }
                OfferViewModel(
                  repository = LocalOfferRepository(app),
                  deviceBridge = DeviceOfferBridge(app),
                  currentUserId = "standalone",
                  isOwner = false,
                )
              }
            },
        )
      GourinandanOfferScreen(
        viewModel = offerViewModel,
        userEmail = null,
        isFirebaseConfigured = false,
      )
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
    val resolvedEmail =
      user.email?.takeIf { it.isNotBlank() }
        ?: user.providerData.firstNotNullOfOrNull { info -> info.email?.takeIf { it.isNotBlank() } }
    val isOwner = resolvedEmail?.equals(OWNER_EMAIL, ignoreCase = true) == true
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
      GourinandanOfferScreen(viewModel = offerViewModel, userEmail = resolvedEmail)
    }
  }
}
