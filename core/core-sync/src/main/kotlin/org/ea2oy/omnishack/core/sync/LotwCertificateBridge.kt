package org.ea2oy.omnishack.core.sync

import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.ea2oy.omnishack.core.model.QsoRecord
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Security
import java.security.Signature
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.zip.GZIPOutputStream

data class LotwCertificateInfo(
    val alias: String,
    val subjectDn: String,
    val serialHex: String,
    val notBeforeMillis: Long,
    val notAfterMillis: Long
) {
    fun isValidAt(utcMillis: Long = System.currentTimeMillis()): Boolean =
        utcMillis in notBeforeMillis..notAfterMillis
}

/**
 * Native Kotlin LoTW PKCS#12 (.p12) & GABBI/TQ8 cryptographic bridge (Carbon Review §1.5 / TaffyQSL pattern).
 * Uses MIT-licensed BouncyCastle (bcpkix-jdk18on) to read legacy ARRL TQSL .p12 certificates without
 * compiling GPLv3-incompatible tqsllib.
 */
object LotwCertificateBridge {

    init {
        if (Security.getProvider("BC") == null) {
            Security.addProvider(BouncyCastleProvider())
        }
    }

    fun inspectPkcs12(p12Bytes: ByteArray, password: CharArray): LotwCertificateInfo? {
        val ks = KeyStore.getInstance("PKCS12", "BC")
        ks.load(ByteArrayInputStream(p12Bytes), password)
        val alias = ks.aliases().toList().firstOrNull { ks.isKeyEntry(it) } ?: return null
        val cert = ks.getCertificate(alias) as? X509Certificate ?: return null
        return LotwCertificateInfo(
            alias = alias,
            subjectDn = cert.subjectX500Principal.name,
            serialHex = cert.serialNumber.toString(16).uppercase(),
            notBeforeMillis = cert.notBefore.time,
            notAfterMillis = cert.notAfter.time
        )
    }

    /**
     * Builds a canonical GABBI tQSO block and signs its canonical field concatenation with SHA1withRSA
     * (standard ARRL LoTW tQSO signature) then GZIP-compresses to a .tq8 payload.
     */
    fun buildSignedTq8Payload(
        qsos: List<QsoRecord>,
        myGrid: String,
        privateKey: PrivateKey,
        certSerialHex: String
    ): ByteArray {
        val gabbi = buildString {
            append("<tCERT:1>1\n")
            append("<CERT_SERIAL:${certSerialHex.length}>$certSerialHex\n")
            append("<eor>\n")
            for (q in qsos) {
                val canonicalDate = if (q.qsoDate.length == 8) {
                    "${q.qsoDate.substring(0, 4)}-${q.qsoDate.substring(4, 6)}-${q.qsoDate.substring(6, 8)}"
                } else q.qsoDate
                val canonicalTime = if (q.timeOn.length >= 6) {
                    "${q.timeOn.substring(0, 2)}:${q.timeOn.substring(2, 4)}:${q.timeOn.substring(4, 6)}Z"
                } else q.timeOn
                val canonicalToSign = "${q.band.uppercase()}${q.call.uppercase()}${q.mode.uppercase()}$canonicalDate$canonicalTime${myGrid.uppercase()}"
                val sig = Signature.getInstance("SHA256withRSA").apply {
                    initSign(privateKey)
                    update(canonicalToSign.toByteArray(Charsets.US_ASCII))
                }.sign()
                val sigB64 = Base64.getEncoder().encodeToString(sig)

                append("<REC_TYPE:4>tQSO\n")
                append("<CALL:${q.call.length}>${q.call.uppercase()}\n")
                append("<BAND:${q.band.length}>${q.band.uppercase()}\n")
                append("<MODE:${q.mode.length}>${q.mode.uppercase()}\n")
                append("<QSO_DATE:${canonicalDate.length}>$canonicalDate\n")
                append("<QSO_TIME:${canonicalTime.length}>$canonicalTime\n")
                append("<SIGN_LOTW_V2.0:${sigB64.length}:6>$sigB64\n")
                append("<eor>\n")
            }
        }
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { gz -> gz.write(gabbi.toByteArray(Charsets.UTF_8)) }
        return baos.toByteArray()
    }
}
