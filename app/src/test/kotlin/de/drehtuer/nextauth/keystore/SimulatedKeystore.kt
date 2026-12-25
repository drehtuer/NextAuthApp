package de.drehtuer.nextauth.keystore

import android.security.keystore.KeyGenParameterSpec
import java.io.InputStream
import java.io.OutputStream
import java.security.InvalidAlgorithmParameterException
import java.security.Key
import java.security.KeyStoreException
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import org.junit.rules.ExternalResource

/**
 * Takes the place of the Android Keystore, which the JVM does not have. Its keys are ordinary ones in memory, so it
 * says nothing about the protection by the hardware. The instrumented tests check that on a phone.
 */
class SimulatedKeystore : ExternalResource() {
    val keys = mutableMapOf<String, SecretKey>()

    /** What the keys were created with. */
    val parameters = mutableMapOf<String, KeyGenParameterSpec>()

    /** Is thrown when a key is loaded. */
    var loadProblem: Exception? = null

    /** Is thrown when a key is created. */
    var createProblem: Exception? = null
    var canDelete = true

    private val provider = object : Provider("AndroidKeyStore", 1.0, "Simulated") {
        init {
            putService(service("KeyStore", "AndroidKeyStore") { Store() })
            for (algorithm in listOf("AES", "HmacSHA256")) {
                putService(service("KeyGenerator", algorithm) { Generator(algorithm) })
            }
        }

        private fun service(type: String, algorithm: String, create: () -> Any) =
            object : Service(this, type, algorithm, "Simulated", null, null) {
                override fun newInstance(constructorParameter: Any?): Any = create()
            }
    }

    override fun before() {
        Security.addProvider(provider)
    }

    override fun after() = Security.removeProvider(provider.name)

    private inner class Generator(private val algorithm: String) : KeyGeneratorSpi() {
        private var spec: KeyGenParameterSpec? = null

        override fun engineInit(params: AlgorithmParameterSpec, random: SecureRandom?) {
            spec = params as? KeyGenParameterSpec ?: throw InvalidAlgorithmParameterException()
        }

        override fun engineInit(random: SecureRandom?) = throw UnsupportedOperationException()

        override fun engineInit(keysize: Int, random: SecureRandom?) = throw UnsupportedOperationException()

        override fun engineGenerateKey(): SecretKey {
            createProblem?.let { throw it }
            val spec = checkNotNull(spec)
            val key = SecretKeySpec(SecureRandom().generateSeed(spec.keySize / Byte.SIZE_BITS), algorithm)
            // A new key takes the place of one that no longer works.
            loadProblem = null
            keys[spec.keystoreAlias] = key
            parameters[spec.keystoreAlias] = spec
            return key
        }
    }

    /** Only what the app uses does something. */
    @Suppress("TooManyFunctions") // KeyStoreSpi has this many.
    private inner class Store : KeyStoreSpi() {
        override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit

        override fun engineGetKey(alias: String, password: CharArray?): Key? {
            loadProblem?.let { throw it }
            return keys[alias]
        }

        override fun engineDeleteEntry(alias: String) {
            if (!canDelete) throw KeyStoreException()
            keys -= alias
        }

        override fun engineContainsAlias(alias: String) = alias in keys

        override fun engineIsKeyEntry(alias: String) = alias in keys

        override fun engineAliases(): Enumeration<String> = Collections.enumeration(keys.keys)

        override fun engineSize() = keys.size

        override fun engineIsCertificateEntry(alias: String) = false

        override fun engineGetCertificate(alias: String): Certificate? = null

        override fun engineGetCertificateChain(alias: String): Array<Certificate>? = null

        override fun engineGetCertificateAlias(certificate: Certificate): String? = null

        override fun engineGetCreationDate(alias: String): Date? = null

        override fun engineSetKeyEntry(alias: String, key: Key, password: CharArray?, chain: Array<Certificate>?) =
            throw UnsupportedOperationException()

        override fun engineSetKeyEntry(alias: String, key: ByteArray, chain: Array<Certificate>?) =
            throw UnsupportedOperationException()

        override fun engineSetCertificateEntry(alias: String, certificate: Certificate) =
            throw UnsupportedOperationException()

        override fun engineStore(stream: OutputStream?, password: CharArray?) = throw UnsupportedOperationException()
    }
}
