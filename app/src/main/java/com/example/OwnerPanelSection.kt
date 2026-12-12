package com.example

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun OwnerPanelSection(
  language: AppLanguage,
  offersStream: OffersStreamState,
  isMutating: Boolean,
  onAddOffer: (mr: String, hi: String, en: String, onDone: (Boolean) -> Unit) -> Unit,
  onUpdateOffer:
    (offerId: String, mr: String, hi: String, en: String, active: Boolean, onDone: (Boolean) -> Unit) -> Unit,
  onToggleOffer: (offerId: String, active: Boolean) -> Unit,
  onDeleteOffer: (offerId: String) -> Unit,
) {
  var mrInput by remember { mutableStateOf("") }
  var hiInput by remember { mutableStateOf("") }
  var enInput by remember { mutableStateOf("") }
  var validationError by remember { mutableStateOf<String?>(null) }
  var editingOffer by remember { mutableStateOf<ShopOffer?>(null) }

  val titleText =
    when (language) {
      AppLanguage.MARATHI -> "🔑 मालक पॅनेल – ऑफर्स व्यवस्थापित करा"
      AppLanguage.HINDI -> "🔑 मालिक पैनल – ऑफर्स प्रबंधन"
      AppLanguage.ENGLISH -> "🔑 Owner Panel – Manage Offers"
    }
  val mrPlaceholder =
    when (language) {
      AppLanguage.MARATHI -> "ऑफर (मराठी) *"
      AppLanguage.HINDI -> "ऑफर (मराठी)"
      AppLanguage.ENGLISH -> "Offer (Marathi)"
    }
  val hiPlaceholder = "हिंदी (optional)"
  val enPlaceholder = "English (optional)"
  val addBtnLabel =
    when (language) {
      AppLanguage.MARATHI -> "+ ऑफर जोडा आणि ग्राहकांना दाखवा"
      AppLanguage.HINDI -> "+ ऑफर जोड़ें और ग्राहकों को दिखाएं"
      AppLanguage.ENGLISH -> "+ Add & Publish Offer"
    }
  val emptyMsg =
    when (language) {
      AppLanguage.MARATHI -> "अजून कोणतीही ऑफर जोडलेली नाही. वरून तुमची पहिली ऑफर जोडा."
      AppLanguage.HINDI -> "अभी कोई ऑफर नहीं जुड़ा है। ऊपर से अपना पहला ऑफर जोड़ें।"
      AppLanguage.ENGLISH -> "No offers added yet. Add your first offer above."
    }
  val requireOneTextMsg =
    when (language) {
      AppLanguage.MARATHI -> "कृपया किमान एका भाषेत ऑफर लिहा."
      AppLanguage.HINDI -> "कृपया कम से कम एक भाषा में ऑफर लिखें।"
      AppLanguage.ENGLISH -> "Please enter offer text in at least one language."
    }

  Column(
    modifier = Modifier.fillMaxWidth().testTag("owner_panel_section"),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(16.dp),
      colors =
        CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        ),
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = titleText,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
        )

        OutlinedTextField(
          value = mrInput,
          onValueChange = {
            if (it.length <= MAX_OFFER_LENGTH) mrInput = it
            validationError = null
          },
          label = { Text(mrPlaceholder) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("owner_input_mr"),
        )
        OutlinedTextField(
          value = hiInput,
          onValueChange = {
            if (it.length <= MAX_OFFER_LENGTH) hiInput = it
            validationError = null
          },
          label = { Text(hiPlaceholder) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("owner_input_hi"),
        )
        OutlinedTextField(
          value = enInput,
          onValueChange = {
            if (it.length <= MAX_OFFER_LENGTH) enInput = it
            validationError = null
          },
          label = { Text(enPlaceholder) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("owner_input_en"),
        )

        if (validationError != null) {
          Text(
            text = validationError!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        Button(
          onClick = {
            if (mrInput.isBlank() && hiInput.isBlank() && enInput.isBlank()) {
              validationError = requireOneTextMsg
              return@Button
            }
            onAddOffer(mrInput, hiInput, enInput) { success ->
              if (success) {
                mrInput = ""
                hiInput = ""
                enInput = ""
              }
            }
          },
          enabled = !isMutating,
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("owner_add_offer_button"),
          shape = RoundedCornerShape(12.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          if (isMutating) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.dp,
            )
          } else {
            Icon(
              imageVector = Icons.Outlined.Add,
              contentDescription = null,
              modifier = Modifier.padding(end = 6.dp),
            )
            Text(addBtnLabel, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    when (offersStream) {
      OffersStreamState.Loading -> {
        Column(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          CircularProgressIndicator()
        }
      }
      is OffersStreamState.Error -> {
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        ) {
          Text(
            text = offersStream.message,
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
          )
        }
      }
      is OffersStreamState.Success -> {
        val offers = offersStream.offers
        if (offers.isEmpty()) {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
              ),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.LocalOffer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
              )
              Text(
                text = emptyMsg,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
              OutlinedButton(
                onClick = {
                  onAddOffer(
                    "चार्जरवर फ्लॅट २०% सूट",
                    "चार्जर पर फ्लैट 20% छूट",
                    "Charger flat 20 % off",
                  ) {}
                },
                enabled = !isMutating,
                modifier = Modifier.testTag("add_sample_offer_button"),
              ) {
                Text("+ Charger flat 20 % off")
              }
            }
          }
        } else {
          offers.forEach { offer ->
            OfferManageRow(
              offer = offer,
              onToggle = { newState -> onToggleOffer(offer.id, newState) },
              onEdit = { editingOffer = offer },
              onDelete = { onDeleteOffer(offer.id) },
            )
          }
        }
      }
    }
  }

  val target = editingOffer
  if (target != null) {
    EditOfferDialog(
      offer = target,
      language = language,
      onDismiss = { editingOffer = null },
      onSave = { mr, hi, en ->
        onUpdateOffer(target.id, mr, hi, en, target.active) { ok ->
          if (ok) editingOffer = null
        }
      },
    )
  }
}

@Composable
private fun OfferManageRow(
  offer: ShopOffer,
  onToggle: (Boolean) -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("owner_offer_row_${offer.id}"),
    shape = RoundedCornerShape(14.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          MaterialTheme.colorScheme.surface.copy(alpha = if (offer.active) 0.85f else 0.45f)
      ),
    border =
      BorderStroke(
        1.dp,
        if (offer.active) MaterialTheme.colorScheme.secondary
        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (offer.mr.isNotBlank()) {
          Text(
            text = offer.mr,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        if (offer.hi.isNotBlank()) {
          Text(
            text = offer.hi,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (offer.en.isNotBlank()) {
          Text(
            text = offer.en,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = if (offer.active) "ON (Live)" else "OFF (Hidden)",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color =
            if (offer.active) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Switch(
        checked = offer.active,
        onCheckedChange = onToggle,
        modifier = Modifier.testTag("toggle_offer_${offer.id}"),
      )
      IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_offer_${offer.id}")) {
        Icon(
          imageVector = Icons.Outlined.Edit,
          contentDescription = "Edit offer",
          tint = MaterialTheme.colorScheme.primary,
        )
      }
      IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_offer_${offer.id}")) {
        Icon(
          imageVector = Icons.Outlined.Delete,
          contentDescription = "Delete offer",
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
private fun EditOfferDialog(
  offer: ShopOffer,
  language: AppLanguage,
  onDismiss: () -> Unit,
  onSave: (String, String, String) -> Unit,
) {
  var mr by remember(offer.id) { mutableStateOf(offer.mr) }
  var hi by remember(offer.id) { mutableStateOf(offer.hi) }
  var en by remember(offer.id) { mutableStateOf(offer.en) }
  var error by remember { mutableStateOf<String?>(null) }

  val title =
    when (language) {
      AppLanguage.MARATHI -> "ऑफर बदला"
      AppLanguage.HINDI -> "ऑफर बदलें"
      AppLanguage.ENGLISH -> "Edit Offer"
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = mr,
          onValueChange = {
            if (it.length <= MAX_OFFER_LENGTH) mr = it
            error = null
          },
          label = { Text("मराठी") },
          singleLine = true,
        )
        OutlinedTextField(
          value = hi,
          onValueChange = {
            if (it.length <= MAX_OFFER_LENGTH) hi = it
            error = null
          },
          label = { Text("हिंदी") },
          singleLine = true,
        )
        OutlinedTextField(
          value = en,
          onValueChange = {
            if (it.length <= MAX_OFFER_LENGTH) en = it
            error = null
          },
          label = { Text("English") },
          singleLine = true,
        )
        if (error != null) {
          Text(
            text = error!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (mr.isBlank() && hi.isBlank() && en.isBlank()) {
            error = "Enter text in at least one language"
            return@Button
          }
          onSave(mr, hi, en)
        }
      ) {
        Text("Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
