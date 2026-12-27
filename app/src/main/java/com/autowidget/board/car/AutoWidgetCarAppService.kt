package com.autowidget.board.car

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator

class AutoWidgetCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        // Allows Android Auto DHU and sideloaded "Unknown Sources" testing on any car head unit.
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(): Session {
        return AutoWidgetSession()
    }

    override fun onCreateSession(sessionInfo: SessionInfo): Session {
        return AutoWidgetSession()
    }
}
