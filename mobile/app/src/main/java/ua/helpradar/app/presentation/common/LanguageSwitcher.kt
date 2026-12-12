package ua.helpradar.app.presentation.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.helpradar.app.R
import ua.helpradar.app.ui.theme.BorderSand
import ua.helpradar.app.ui.theme.CharcoalDark
import ua.helpradar.app.ui.theme.Montserrat
import ua.helpradar.app.ui.theme.OliveGreen
import ua.helpradar.app.util.LocaleManager

@Composable
fun DrawerLanguageSwitcher(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentLanguage by LocaleManager.currentLanguage.collectAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = null,
                tint = CharcoalDark,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(R.string.nav_language),
                fontFamily = Montserrat,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = CharcoalDark
            )
        }

        LanguageTogglePill(
            currentLanguage = currentLanguage,
            onSelectLanguage = { lang -> LocaleManager.setLanguage(context, lang) }
        )
    }
}

@Composable
fun LanguageTogglePill(
    currentLanguage: String,
    onSelectLanguage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        border = BorderStroke(1.dp, BorderSand),
        modifier = modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LanguageOptionChip(
                label = stringResource(R.string.lang_uk_short),
                selected = currentLanguage == LocaleManager.LANG_UK,
                onClick = { onSelectLanguage(LocaleManager.LANG_UK) }
            )
            LanguageOptionChip(
                label = stringResource(R.string.lang_en_short),
                selected = currentLanguage == LocaleManager.LANG_EN,
                onClick = { onSelectLanguage(LocaleManager.LANG_EN) }
            )
        }
    }
}

@Composable
private fun LanguageOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) OliveGreen else Color.Transparent,
        modifier = Modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Text(
                text = label,
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (selected) Color.White else CharcoalDark
            )
        }
    }
}
