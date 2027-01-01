package com.blife_os.bisto.external

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.blife_os.bisto.R
import com.blife_os.bisto.ui.components.SettingsSwitchRow
import com.blife_os.bisto.ui.theme.BlifeTheme

/**
 * Home-screen widgets from slots (G13): next alarm / one-thing, and
 * the room glance (2×2). Content is decided in core/engines/external
 * and rendered by ExternalSurfacesManager; providers only ask for a
 * refresh. Updates happen on alarm change, app start, boot and
 * settings change — no periodic polling, no network.
 */
class NextAlarmWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        ExternalSurfacesManager.refreshAsync(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(
            "blife_widgets", Context.MODE_PRIVATE
        ).edit()
        appWidgetIds.forEach { prefs.remove("one_thing_$it") }
        prefs.apply()
    }
}

class RoomGlanceWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        ExternalSurfacesManager.refreshAsync(context)
    }
}

/**
 * Simple per-widget configuration: whether this widget may show the
 * one-thing title. Cancelling placement removes the widget, which
 * is the system's contract for config activities.
 */
class WidgetConfigActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        val widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val prefs = getSharedPreferences("blife_widgets", Context.MODE_PRIVATE)
        setContent {
            BlifeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var showOneThing by remember {
                        mutableStateOf(prefs.getBoolean("one_thing_$widgetId", true))
                    }
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = stringResource(R.string.widget_config_title),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Spacer(Modifier.size(12.dp))
                        SettingsSwitchRow(
                            title = stringResource(
                                R.string.widget_config_one_thing
                            ),
                            body = stringResource(
                                R.string.widget_config_one_thing_body
                            ),
                            checked = showOneThing,
                            onCheckedChange = { showOneThing = it }
                        )
                        Spacer(Modifier.size(16.dp))
                        Button(onClick = {
                            prefs.edit()
                                .putBoolean("one_thing_$widgetId", showOneThing)
                                .apply()
                            ExternalSurfacesManager.refreshAsync(
                                this@WidgetConfigActivity
                            )
                            setResult(
                                Activity.RESULT_OK,
                                Intent().putExtra(
                                    AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId
                                )
                            )
                            finish()
                        }) {
                            Text(stringResource(R.string.common_done))
                        }
                    }
                }
            }
        }
    }
}
