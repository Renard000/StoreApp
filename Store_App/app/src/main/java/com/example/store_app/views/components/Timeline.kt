package com.example.store_app.views.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.store_app.models.HistoryStep

/** Couleur et libellé d'un statut (dossier ou remboursement). */
fun statusStyle(status: String): Pair<String, Color> = when (status) {
    "submitted" -> "Dossier déposé" to Color(0xFF0984E3)
    "under_review" -> "En cours d'examen" to Color(0xFF6A5AF9)
    "needs_info" -> "Compléments demandés" to Color(0xFFF39C12)
    "approved" -> "Approuvé" to Color(0xFF00A884)
    "rejected" -> "Refusé" to Color(0xFFE53950)
    "withdrawn" -> "Retiré" to Color(0xFF8E8E93)
    "requested" -> "Demande envoyée" to Color(0xFF0984E3)
    "rejected_by_vendor" -> "Refusée par le vendeur" to Color(0xFFF39C12)
    "escalated" -> "Transmise à StoreApp" to Color(0xFF6A5AF9)
    "refunded" -> "Remboursé" to Color(0xFF00A884)
    "cancelled" -> "Annulée" to Color(0xFF8E8E93)
    "failed" -> "Incident de paiement" to Color(0xFFE53950)
    else -> status to Color(0xFF8E8E93)
}

private fun byLabel(by: String) = when (by) {
    "admin" -> "Équipe StoreApp"; "vendor" -> "Vendeur"; "buyer", "user" -> "Vous"; else -> "Automatique"
}

/** Frise verticale de l'historique : chaque étape, sa date, qui l'a faite et la note. */
@Composable
fun HistoryTimeline(steps: List<HistoryStep>, modifier: Modifier = Modifier) {
    Column(modifier) {
        steps.forEachIndexed { index, step ->
            val (label, color) = statusStyle(step.status)
            val last = index == steps.lastIndex
            Row(Modifier.height(IntrinsicSize.Min)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(22.dp)) {
                    Box(Modifier.padding(top = 3.dp).size(if (last) 14.dp else 10.dp).clip(CircleShape).background(color))
                    if (!last) Box(Modifier.width(2.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.padding(bottom = 16.dp)) {
                    Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = if (last) FontWeight.Bold else FontWeight.SemiBold, color = color)
                    Text("${Formatters.dateTime(step.at)} · ${byLabel(step.by)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (step.note.isNotBlank()) Text(step.note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

@Composable
fun StatusPill(status: String, modifier: Modifier = Modifier) {
    val (label, color) = statusStyle(status)
    Text(
        label, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
        modifier = modifier.clip(CircleShape).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
