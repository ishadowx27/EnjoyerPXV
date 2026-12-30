package top.kagg886.pmf.server

import com.hierynomus.mserref.NtStatus
import com.hierynomus.mssmb2.SMBApiException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeoutException

internal const val CONNECT_MILLIS = 10_000

internal class WrongLogin : IOException("Wrong user name or password")

/** A problem said so a person can do something about it. */
class ServerProblem(message: String, cause: Throwable) : IOException(message, cause)

/** Turns whatever a library threw into a [ServerProblem]. */
internal fun explain(error: Throwable, address: ServerAddress): ServerProblem {
    if (error is ServerProblem) return error
    val chain = generateSequence(error) { it.cause }.take(8).toList()
    val statuses = chain.filterIsInstance<SMBApiException>().map { it.status }
    val words = chain.joinToString("\n") { it.message.orEmpty() }
    val host = address.host
    val message = when {
        chain.any { it is WrongLogin } || "Auth fail" in words || "Auth cancel" in words || "Too many authentication" in words ||
            NtStatus.STATUS_LOGON_FAILURE in statuses -> "Wrong user name or password"

        NtStatus.STATUS_ACCESS_DENIED in statuses || "ermission denied" in words -> "This login isn't allowed to do that here"

        NtStatus.STATUS_BAD_NETWORK_NAME in statuses -> "There's no shared folder with that name"

        NtStatus.STATUS_OBJECT_PATH_NOT_FOUND in statuses || NtStatus.STATUS_OBJECT_NAME_NOT_FOUND in statuses || "No such file" in words ->
            "That folder isn't on the server any more"

        NtStatus.STATUS_DISK_FULL in statuses -> "The server's disk is full"

        "HostKey has been changed" in words || ("host key" in words.lowercase() && "changed" in words) ->
            "$host isn't showing the same SSH key as before. If you reinstalled it, open the server's settings and connect again"

        chain.any { it is UnknownHostException } || "UnknownHost" in words -> "Can't find $host. Check the address, or use its number, like 192.168.1.10"

        "EPERM" in words || "Operation not permitted" in words -> "Android isn't letting the app use your local network. Allow it in Settings > Permissions"

        chain.any { it is ConnectException } || "Connection refused" in words ->
            "$host refused the connection on port ${address.port}. Is ${address.type} turned on there?"

        chain.any { it is SocketTimeoutException || it is NoRouteToHostException || it is TimeoutException } || "timeout" in words.lowercase() ->
            "No answer from $host. Is it on, and are you on the same network?"

        else -> chain.firstNotNullOfOrNull { it.message?.trim()?.ifEmpty { null } } ?: "Something went wrong with $host"
    }
    return ServerProblem(message, error)
}
