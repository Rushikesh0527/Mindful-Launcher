package com.lu4p.fokuslauncher.ui.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.lu4p.fokuslauncher.WidgetConfigurationActivity

/**
 * Handles [WidgetPageEvent]s (system bind permission prompt, widget configuration activity, and
 * toast feedback) for any screen that hosts or adds Android AppWidgets via [WidgetPageViewModel].
 */
@Composable
fun WidgetHostEventHandler(viewModel: WidgetPageViewModel) {
    val context = LocalContext.current
    val bindLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                    result ->
                viewModel.onBindResult(result.resultCode == Activity.RESULT_OK)
            }
    val configureLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                    result ->
                viewModel.onConfigureResult(result.resultCode == Activity.RESULT_OK)
            }

    LaunchedEffect(viewModel, context) {
        viewModel.events.collect { event ->
            when (event) {
                is WidgetPageEvent.RequestBind -> {
                    bindLauncher.launch(
                            Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, event.appWidgetId)
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, event.provider)
                            }
                    )
                }
                is WidgetPageEvent.RequestConfigure -> {
                    configureLauncher.launch(
                            WidgetConfigurationActivity.createIntent(context, event.appWidgetId)
                    )
                }
                is WidgetPageEvent.ShowToast ->
                        Toast.makeText(context, event.messageRes, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
