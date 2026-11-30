package fr.eink.horlogemeteo

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Affichage de l'alarme en plein écran même quand l'appareil est déverrouillé.
 * Android bloque l'ouverture d'un écran depuis l'arrière-plan (il montre alors une simple bannière),
 * sauf pour les applis autorisées à « s'afficher par-dessus les autres applis ».
 */
object FullScreenHelper {

    fun canOverlay(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun openOverlaySettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    /** Propose l'autorisation (une seule fois par lancement d'écran, si elle manque). */
    fun askIfNeeded(activity: Activity) {
        if (canOverlay(activity)) return
        AlertDialog.Builder(activity, R.style.InkDialog)
            .setTitle("Alarme en plein écran")
            .setMessage(
                "Pour que l'alarme s'affiche en plein écran même quand l'appareil est déverrouillé " +
                    "(et pas seulement en bannière), autorisez « Horloge Météo » à s'afficher " +
                    "par-dessus les autres applis.",
            )
            .setPositiveButton("Autoriser") { _, _ -> openOverlaySettings(activity) }
            .setNegativeButton("Plus tard", null)
            .show()
    }

    /**
     * Ouvre l'écran d'alarme depuis le service. Avec l'autorisation de superposition, on pose
     * brièvement une fenêtre invisible de 1 pixel : exigé par Android 15+ pour ouvrir un écran
     * depuis l'arrière-plan.
     */
    fun launch(context: Context, intent: Intent) {
        var overlay: View? = null
        val wm = context.getSystemService(WindowManager::class.java)
        if (canOverlay(context) && wm != null) {
            runCatching {
                val v = View(context)
                val lp = WindowManager.LayoutParams(
                    1, 1,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT,
                ).apply { gravity = Gravity.TOP or Gravity.START }
                wm.addView(v, lp)
                overlay = v
            }
        }
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        overlay?.let { v ->
            Handler(Looper.getMainLooper()).postDelayed({ runCatching { wm?.removeView(v) } }, 3_000)
        }
    }
}
