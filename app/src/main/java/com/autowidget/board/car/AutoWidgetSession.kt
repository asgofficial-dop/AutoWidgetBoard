package com.autowidget.board.car

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.Screen
import androidx.car.app.Session
import com.autowidget.board.data.LiveDashboardHub

class AutoWidgetSession : Session() {

    override fun onCreateScreen(intent: Intent): Screen {
        LiveDashboardHub.updatePermissions { it.copy(isCarConnected = true) }
        LiveDashboardHub.setDarkMode(carContext.isDarkMode)
        return DashboardCarScreen(carContext)
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        super.onCarConfigurationChanged(newConfiguration)
        LiveDashboardHub.setDarkMode(carContext.isDarkMode)
    }
}
