# Gson utiliza reflexión para estos DTO de contrato HTTP.
-keep class ar.edu.dai.robotmonitor.remote.RobotDto { *; }
-keep class ar.edu.dai.robotmonitor.remote.OperationReply { *; }
-keep class ar.edu.dai.robotmonitor.remote.OperatorDto { *; }

# collectAsStateWithLifecycle (Lifecycle 2.8) busca este getter de Compose 1.6 por reflexión.
# Sin la regla, Release compila pero se cierra al abrir: "LocalLifecycleOwner not present".
-keep public class androidx.compose.ui.platform.AndroidCompositionLocals_androidKt {
    public static *** getLocalLifecycleOwner();
}
