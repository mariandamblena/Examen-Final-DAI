package ar.edu.dai.robotmonitor

import android.app.Application
import ar.edu.dai.robotmonitor.data.DefaultOperatorRepository
import ar.edu.dai.robotmonitor.data.DefaultRobotRepository
import ar.edu.dai.robotmonitor.domain.OperatorRepository
import ar.edu.dai.robotmonitor.domain.RobotRepository
import ar.edu.dai.robotmonitor.local.RobotDatabase
import ar.edu.dai.robotmonitor.mock.MockSettings
import ar.edu.dai.robotmonitor.remote.ApiClient

/** Crea las dependencias una sola vez por proceso, para no repetir Retrofit y OkHttp al rotar. */
class RobotMonitorApp : Application() {
    private val client by lazy { ApiClient(MockSettings(this)) }

    val robotRepository: RobotRepository by lazy {
        DefaultRobotRepository(client.api, RobotDatabase.get(this).robotDao())
    }
    val operatorRepository: OperatorRepository by lazy { DefaultOperatorRepository(client) }
}
