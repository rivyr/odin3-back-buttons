package com.odinremap

import android.os.IBinder
import android.os.Parcel

/**
 * Talks to AYN's `PServerBinder`, a root shell helper that ships on stock Odin firmware.
 * Protocol (same as OdinTools / OdinHub): transaction 0, in = String[]{cmd, "1"},
 * out = byte[] of the command's stdout.
 *
 * This app only ever sends the fixed commands built in [ButtonSettings].
 */
object PServer {
    class Unavailable(message: String, cause: Throwable? = null) : Exception(message, cause)

    private fun binder(): IBinder {
        val binder = try {
            Class.forName("android.os.ServiceManager")
                .getMethod("getService", String::class.java)
                .invoke(null, "PServerBinder") as IBinder?
        } catch (e: Exception) {
            throw Unavailable("Can't look up PServerBinder: ${e.message}", e)
        }
        return binder ?: throw Unavailable("PServerBinder service not found on this firmware")
    }

    /** Runs [cmd] as root and returns its output. */
    fun run(cmd: String): String {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeStringArray(arrayOf(cmd, "1"))
            val ok = try {
                binder().transact(0, data, reply, 0)
            } catch (e: Unavailable) {
                throw e
            } catch (e: Exception) {
                throw Unavailable("PServerBinder call failed: ${e.message}", e)
            }
            if (!ok) throw Unavailable("PServerBinder rejected the call")
            return reply.createByteArray()?.toString(Charsets.UTF_8)?.trim().orEmpty()
        } finally {
            data.recycle()
            reply.recycle()
        }
    }
}
