package com.example

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun GourinandanOfferScreen(
  viewModel: OfferViewModel,
  userEmail: String?,
  isFirebaseConfigured: Boolean = true,
) {
  val locationState by viewModel.locationState.collectAsStateWithLifecycle()
  val offersStream by viewModel.offersStream.collectAsStateWithLifecycle()
  val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
  val isOwnerActive by viewModel.isOwnerActive.collectAsStateWithLifecycle()
  val copy = remember(locationState.language) { copyFor(locationState.language) }
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var showOwnerPanel by remember(viewModel.currentUserId) { mutableStateOf(viewModel.isOwner) }
  var showOwnerPinDialog by remember { mutableStateOf(false) }

  val activeOffers =
    remember(offersStream) {
      (offersStream as? OffersStreamState.Success)?.offers?.filter { it.active }.orEmpty()
    }
  val isNearWithOffer =
    locationState.checkState == LocationCheckState.POSITION &&
      (locationState.distanceMeters ?: Double.MAX_VALUE) <= SHOP_RADIUS_METERS &&
      activeOffers.isNotEmpty()

  fun hasLocationPermission(): Boolean {
    val fine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      permissions ->
      val granted =
        permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      if (granted) {
        viewModel.startLocationTracking()
      } else {
        viewModel.onPermissionDenied()
      }
    }

  fun onCheckOffersClick() {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !NotificationHelper.hasNotificationPermission(context)
    ) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    if (hasLocationPermission()) {
      viewModel.startLocationTracking()
    } else {
      locationPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.ACCESS_FINE_LOCATION,
          Manifest.permission.ACCESS_COARSE_LOCATION,
        )
      )
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          if (locationState.started && hasLocationPermission()) {
            viewModel.startLocationTracking()
          } else if (
            locationState.checkState == LocationCheckState.GPS_OFF && viewModel.isLocationEnabled()
          ) {
            if (hasLocationPermission()) {
              viewModel.startLocationTracking()
            }
          }
        }
        Lifecycle.Event.ON_PAUSE -> viewModel.stopLocationUpdates()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val bgBrush =
    Brush.radialGradient(
      colors = listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.background),
      center = Offset(500f, 0f),
      radius = 1500f,
    )

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().background(bgBrush).padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 480.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        if (isFirebaseConfigured) {
          AccountHeaderBar(
            userEmail = userEmail,
            isOwner = isOwnerActive,
            onSignOut = {
              viewModel.stopLocationUpdates()
              signOutUser(credentialManager, coroutineScope)
            },
          )
          Spacer(modifier = Modifier.height(10.dp))
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (isOwnerActive) {
              Surface(
                onClick = {
                  viewModel.lockStandaloneOwner()
                  showOwnerPanel = false
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("standalone_owner_lock_button"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text =
                      when (locationState.language) {
                        AppLanguage.MARATHI -> "मालक लॉक करा"
                        AppLanguage.HINDI -> "मालिक लॉक करें"
                        AppLanguage.ENGLISH -> "Lock Owner"
                      },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.secondary,
                  )
                }
              }
            } else {
              Surface(
                onClick = { showOwnerPinDialog = true },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.testTag("standalone_owner_button"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text =
                      when (locationState.language) {
                        AppLanguage.MARATHI -> "मालक लॉगिन"
                        AppLanguage.HINDI -> "मालिक लॉगिन"
                        AppLanguage.ENGLISH -> "Owner"
                      },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
        }

        LanguageSwitcher(
          selected = locationState.language,
          onSelect = viewModel::selectLanguage,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text = "Gourinandan Mobile Shop",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text = copy.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        if (isOwnerActive) {
          Spacer(modifier = Modifier.height(12.dp))
          OwnerModeToggle(
            language = locationState.language,
            showOwnerPanel = showOwnerPanel,
            onToggle = { showOwnerPanel = it },
          )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isOwnerActive && showOwnerPanel) {
          OwnerPanelSection(
            language = locationState.language,
            offersStream = offersStream,
            isMutating = isMutating,
            onAddOffer = { mr, hi, en, onDone ->
              viewModel.addOffer(mr, hi, en) { res ->
                onDone(res.isSuccess)
                coroutineScope.launch {
                  snackbarHostState.showSnackbar(
                    if (res.isSuccess) "Offer published!"
                    else res.exceptionOrNull()?.localizedMessage ?: "Failed to add offer"
                  )
                }
              }
            },
            onUpdateOffer = { id, mr, hi, en, active, onDone ->
              viewModel.updateOffer(id, mr, hi, en, active) { res ->
                onDone(res.isSuccess)
                coroutineScope.launch {
                  snackbarHostState.showSnackbar(
                    if (res.isSuccess) "Offer updated!"
                    else res.exceptionOrNull()?.localizedMessage ?: "Failed to update offer"
                  )
                }
              }
            },
            onToggleOffer = { id, newActive ->
              viewModel.toggleOfferActive(id, newActive) { res ->
                if (res.isFailure) {
                  coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                      res.exceptionOrNull()?.localizedMessage ?: "Failed to update offer"
                    )
                  }
                }
              }
            },
            onDeleteOffer = { id ->
              viewModel.deleteOffer(id) { res ->
                coroutineScope.launch {
                  snackbarHostState.showSnackbar(
                    if (res.isSuccess) "Offer deleted"
                    else res.exceptionOrNull()?.localizedMessage ?: "Failed to delete offer"
                  )
                }
              }
            },
          )
        } else {
          RadarPulse(isOfferActive = isNearWithOffer)

          Spacer(modifier = Modifier.height(14.dp))

          OfferStatusCard(
            locationState = locationState,
            offersStream = offersStream,
            activeOffers = activeOffers,
            copy = copy,
          )

          Spacer(modifier = Modifier.height(14.dp))

          Button(
            onClick = ::onCheckOffersClick,
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("check_offer_button"),
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
          ) {
            Text(
              text = if (locationState.started) copy.btnChecking else copy.btnCheck,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              textAlign = TextAlign.Center,
            )
          }

          AnimatedVisibility(
            visible =
              locationState.checkState == LocationCheckState.DENIED ||
                locationState.checkState == LocationCheckState.GPS_OFF
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (locationState.checkState == LocationCheckState.GPS_OFF) {
                OutlinedButton(
                  onClick = {
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                  },
                  modifier = Modifier.weight(1f).testTag("open_gps_settings_button"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp),
                  )
                  Text(stringResource(R.string.open_location_settings))
                }
              } else {
                OutlinedButton(
                  onClick = {
                    val intent =
                      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                      }
                    context.startActivity(intent)
                  },
                  modifier = Modifier.weight(1f).testTag("open_settings_button"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp),
                  )
                  Text(stringResource(R.string.open_settings))
                }
              }
            }
          }

          if (!isNearWithOffer) {
            Spacer(modifier = Modifier.height(16.dp))
            CustomerOffersShowcaseCard(
              offersStream = offersStream,
              activeOffers = activeOffers,
              language = locationState.language,
              emptyMessage = copy.noOffer,
            )
          }

          Spacer(modifier = Modifier.height(16.dp))

          InfoActionCard(
            description = copy.address,
            buttonText = copy.directionsBtn,
            buttonTestTag = "directions_button",
            filled = false,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.primary,
            onClick = {
              val mapUrl =
                "https://www.google.com/maps/search/?api=1&query=" + Uri.encode(SHOP_MAPS_QUERY)
              launchExternalUri(context, Uri.parse(mapUrl)) {
                coroutineScope.launch {
                  snackbarHostState.showSnackbar(context.getString(R.string.external_link_error))
                }
              }
            },
          )

          Spacer(modifier = Modifier.height(14.dp))

          InfoActionCard(
            description = copy.igTitle,
            buttonText = copy.igBtn,
            buttonTestTag = "instagram_button",
            filled = true,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            onClick = {
              launchExternalUri(context, Uri.parse(SHOP_INSTAGRAM_URL)) {
                coroutineScope.launch {
                  snackbarHostState.showSnackbar(context.getString(R.string.external_link_error))
                }
              }
            },
          )

          Spacer(modifier = Modifier.height(14.dp))

          InfoActionCard(
            description = copy.waTitle,
            buttonText = copy.waBtn,
            buttonTestTag = "whatsapp_button",
            filled = true,
            containerColor = Color(0xFF25D366),
            contentColor = Color(0xFF04200F),
            onClick = {
              val waUrl =
                "https://wa.me/$SHOP_WHATSAPP_NUMBER?text=" + Uri.encode(copy.waMessage)
              launchExternalUri(context, Uri.parse(waUrl)) {
                coroutineScope.launch {
                  snackbarHostState.showSnackbar(context.getString(R.string.external_link_error))
                }
              }
            },
          )

          Spacer(modifier = Modifier.height(14.dp))

          Text(
            text = copy.note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 8.dp),
          )
        }
      }
    }

    if (showOwnerPinDialog) {
      OwnerPinDialog(
        language = locationState.language,
        isCreatingPin = !viewModel.hasStandaloneOwnerPin(),
        onDismiss = { showOwnerPinDialog = false },
        onSubmitPin = { pin ->
          val ok =
            if (!viewModel.hasStandaloneOwnerPin()) {
              viewModel.setupStandaloneOwnerPin(pin)
            } else {
              viewModel.unlockStandaloneOwner(pin)
            }
          if (ok) {
            showOwnerPinDialog = false
            showOwnerPanel = true
          }
          ok
        },
      )
    }
  }
}

@Composable
private fun CustomerOffersShowcaseCard(
  offersStream: OffersStreamState,
  activeOffers: List<ShopOffer>,
  language: AppLanguage,
  emptyMessage: String,
) {
  val title =
    when (language) {
      AppLanguage.MARATHI -> "🎁 आजच्या दुकानातील खास ऑफर्स"
      AppLanguage.HINDI -> "🎁 आज के दुकान के खास ऑफर्स"
      AppLanguage.ENGLISH -> "🎁 Today's Shop Offers"
    }
  val subHint =
    when (language) {
      AppLanguage.MARATHI -> "Gourinandan Mobile Shop मध्ये उपलब्ध"
      AppLanguage.HINDI -> "Gourinandan Mobile Shop में उपलब्ध"
      AppLanguage.ENGLISH -> "Available at Gourinandan Mobile Shop"
    }

  Card(
    modifier = Modifier.fillMaxWidth().testTag("customer_offers_showcase_card"),
    shape = RoundedCornerShape(16.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.weight(1f),
        )
        if (activeOffers.isNotEmpty()) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
          ) {
            Text(
              text = "${activeOffers.size}",
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.secondary,
            )
          }
        }
      }

      when (offersStream) {
        OffersStreamState.Loading -> {
          Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
          }
        }
        is OffersStreamState.Error -> {
          Text(
            text = offersStream.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
        is OffersStreamState.Success -> {
          if (activeOffers.isEmpty()) {
            Text(
              text = emptyMessage,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            activeOffers.forEach { offer ->
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.LocalOffer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = offer.textFor(language),
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = subHint,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun OwnerPinDialog(
  language: AppLanguage,
  isCreatingPin: Boolean,
  onDismiss: () -> Unit,
  onSubmitPin: (String) -> Boolean,
) {
  var pinInput by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val title =
    when {
      isCreatingPin && language == AppLanguage.MARATHI -> "🔑 मालक पिन (PIN) सेट करा"
      isCreatingPin && language == AppLanguage.HINDI -> "🔑 मालिक पिन (PIN) सेट करें"
      isCreatingPin -> "🔑 Set Owner PIN"
      language == AppLanguage.MARATHI -> "🔑 मालक पिन टाका"
      language == AppLanguage.HINDI -> "🔑 मालिक पिन दर्ज करें"
      else -> "🔑 Enter Owner PIN"
    }
  val hint =
    when {
      isCreatingPin && language == AppLanguage.MARATHI ->
        "ऑफर्स बदलण्यासाठी तुमचा ४ अंकी मालक पिन तयार करा."
      isCreatingPin && language == AppLanguage.HINDI ->
        "ऑफर्स जोड़ने और बदलने के लिए अपना 4 अंकों का मालिक पिन बनाएं।"
      isCreatingPin -> "Create a 4+ digit PIN to protect your Owner Offer panel."
      language == AppLanguage.MARATHI -> "मालक पॅनेल उघडण्यासाठी तुमचा पिन टाका."
      language == AppLanguage.HINDI -> "मालिक पैनल खोलने के लिए अपना पिन डालें।"
      else -> "Enter your Owner PIN to manage offers."
    }
  val invalidMsg =
    when {
      isCreatingPin && language == AppLanguage.MARATHI -> "किमान ४ अंकी पिन टाका."
      isCreatingPin && language == AppLanguage.HINDI -> "कम से कम 4 अंकों का पिन डालें।"
      isCreatingPin -> "Please enter at least 4 characters."
      language == AppLanguage.MARATHI -> "चुकीचा पिन. कृपया पुन्हा प्रयत्न करा."
      language == AppLanguage.HINDI -> "गलत पिन। कृपया फिर से प्रयास करें।"
      else -> "Incorrect PIN. Please try again."
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text = hint, style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
          value = pinInput,
          onValueChange = {
            if (it.length <= 12) pinInput = it
            errorMsg = null
          },
          singleLine = true,
          label = { Text("PIN") },
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth().testTag("owner_pin_input"),
        )
        if (errorMsg != null) {
          Text(
            text = errorMsg!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (!onSubmitPin(pinInput)) {
            errorMsg = invalidMsg
          }
        },
        modifier = Modifier.testTag("owner_pin_submit_button"),
      ) {
        Text(
          when (language) {
            AppLanguage.MARATHI -> if (isCreatingPin) "पिन सेट करा" else "उघडा"
            AppLanguage.HINDI -> if (isCreatingPin) "पिन सेट करें" else "खोलें"
            AppLanguage.ENGLISH -> if (isCreatingPin) "Set PIN" else "Unlock"
          }
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(
          when (language) {
            AppLanguage.MARATHI -> "रद्द करा"
            AppLanguage.HINDI -> "रद्द करें"
            AppLanguage.ENGLISH -> "Cancel"
          }
        )
      }
    },
  )
}

@Composable
private fun AccountHeaderBar(
  userEmail: String?,
  isOwner: Boolean,
  onSignOut: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector =
            if (isOwner) Icons.Outlined.AdminPanelSettings else Icons.Outlined.Storefront,
          contentDescription = null,
          tint =
            if (isOwner) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text =
            if (isOwner) "Owner"
            else (userEmail?.substringBefore('@') ?: "Customer"),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
      Icon(
        imageVector = Icons.AutoMirrored.Outlined.Logout,
        contentDescription = "Sign out",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun OwnerModeToggle(
  language: AppLanguage,
  showOwnerPanel: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  val ownerLabel =
    when (language) {
      AppLanguage.MARATHI -> "🔑 मालक पॅनेल"
      AppLanguage.HINDI -> "🔑 मालिक पैनल"
      AppLanguage.ENGLISH -> "🔑 Owner Panel"
    }
  val customerLabel =
    when (language) {
      AppLanguage.MARATHI -> "ग्राहक व्ह्यू"
      AppLanguage.HINDI -> "ग्राहक व्यू"
      AppLanguage.ENGLISH -> "Customer View"
    }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
  ) {
    FilterChip(
      selected = showOwnerPanel,
      onClick = { onToggle(true) },
      label = { Text(ownerLabel, fontWeight = FontWeight.Bold) },
      modifier = Modifier.testTag("mode_owner_chip"),
    )
    FilterChip(
      selected = !showOwnerPanel,
      onClick = { onToggle(false) },
      label = { Text(customerLabel, fontWeight = FontWeight.Bold) },
      modifier = Modifier.testTag("mode_customer_chip"),
    )
  }
}

@Composable
fun LanguageSwitcher(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    AppLanguage.entries.forEach { lang ->
      val isSelected = lang == selected
      Surface(
        onClick = { onSelect(lang) },
        shape = CircleShape,
        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        border =
          BorderStroke(
            1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
          ),
        modifier = Modifier.testTag("lang_${lang.code}"),
      ) {
        Text(
          text = lang.label,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          style =
            MaterialTheme.typography.bodyMedium.copy(
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            ),
          color =
            if (isSelected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun RadarPulse(isOfferActive: Boolean) {
  val ringColor =
    if (isOfferActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
  val transition = rememberInfiniteTransition(label = "radar")

  val progress1 by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 3000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "ring1",
    )
  val progress2 = (progress1 + 0.33f) % 1f
  val progress3 = (progress1 + 0.66f) % 1f

  Canvas(modifier = Modifier.size(140.dp).testTag("radar_pulse")) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxRadius = size.minDimension / 2f
    val strokePx = 2.dp.toPx()

    listOf(progress1, progress2, progress3).forEach { p ->
      val scale = 0.35f + p * 0.65f
      val alpha = (1f - p) * 0.9f
      drawCircle(
        color = ringColor.copy(alpha = alpha),
        radius = maxRadius * scale,
        center = center,
        style = Stroke(width = strokePx),
      )
    }

    drawCircle(color = ringColor.copy(alpha = 0.25f), radius = maxRadius * 0.36f, center = center)
    drawCircle(color = ringColor, radius = maxRadius * 0.26f, center = center)
  }
}

@Composable
private fun OfferStatusCard(
  locationState: LocationUiState,
  offersStream: OffersStreamState,
  activeOffers: List<ShopOffer>,
  copy: LocalizedCopy,
) {
  val isWin =
    locationState.checkState == LocationCheckState.POSITION &&
      (locationState.distanceMeters ?: Double.MAX_VALUE) <= SHOP_RADIUS_METERS &&
      activeOffers.isNotEmpty()
  val borderColor =
    if (isWin) MaterialTheme.colorScheme.secondary
    else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)

  Card(
    modifier = Modifier.fillMaxWidth().testTag("offer_status_card"),
    shape = RoundedCornerShape(18.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
      ),
    border = BorderStroke(1.dp, borderColor),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      when (locationState.checkState) {
        LocationCheckState.IDLE -> {
          Text(
            text = copy.idle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
        LocationCheckState.FINDING -> {
          Text(
            text = copy.finding,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
        LocationCheckState.DENIED -> {
          Text(
            text = copy.denied,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
        LocationCheckState.GPS_OFF -> {
          Text(
            text = copy.gpsOff,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
        LocationCheckState.POSITION -> {
          val dist = locationState.distanceMeters ?: 0.0
          if (dist <= SHOP_RADIUS_METERS) {
            when (offersStream) {
              OffersStreamState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
              }
              is OffersStreamState.Error -> {
                Text(
                  text = offersStream.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.error,
                  textAlign = TextAlign.Center,
                )
              }
              is OffersStreamState.Success -> {
                if (activeOffers.isNotEmpty()) {
                  Text(
                    text = "${copy.nearShop} (${formatDistance(dist)})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center,
                  )
                  activeOffers.forEach { offer ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                      text = offer.textFor(locationState.language),
                      style =
                        MaterialTheme.typography.headlineSmall.copy(
                          fontWeight = FontWeight.ExtraBold,
                          fontSize = 24.sp,
                        ),
                      color = MaterialTheme.colorScheme.onSurface,
                      textAlign = TextAlign.Center,
                    )
                  }
                } else {
                  Text(
                    text = copy.noOffer,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }
          } else {
            Text(
              text = formatDistance(dist),
              style =
                MaterialTheme.typography.headlineMedium.copy(
                  fontFamily = FontFamily.Monospace,
                  fontSize = 30.sp,
                  letterSpacing = 2.sp,
                  fontWeight = FontWeight.Bold,
                ),
              color = MaterialTheme.colorScheme.primary,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = copy.farPrefix,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun InfoActionCard(
  description: String,
  buttonText: String,
  buttonTestTag: String,
  filled: Boolean,
  containerColor: Color,
  contentColor: Color,
  onClick: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(10.dp))
      if (filled) {
        Button(
          onClick = onClick,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag(buttonTestTag),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = containerColor,
              contentColor = contentColor,
            ),
        ) {
          Text(
            text = buttonText,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
          )
        }
      } else {
        OutlinedButton(
          onClick = onClick,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag(buttonTestTag),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, containerColor),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        ) {
          Text(
            text = buttonText,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}

private fun launchExternalUri(context: Context, uri: Uri, onFailure: () -> Unit) {
  val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  try {
    context.startActivity(intent)
  } catch (_: ActivityNotFoundException) {
    onFailure()
  }
}
