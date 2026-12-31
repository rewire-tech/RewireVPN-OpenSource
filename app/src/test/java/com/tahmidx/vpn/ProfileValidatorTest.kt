package com.tahmidx.vpn

import com.tahmidx.vpn.data.local.ProfileValidator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileValidatorTest {
    private val valid = "client\ndev tun\nremote example.invalid 1194\nremote-cert-tls server\n<ca>\nplaceholder\n</ca>"

    @Test fun acceptsInlineMaterial() = assertNull(ProfileValidator.validate(valid))
    @Test fun rejectsScriptExecution() = assertNotNull(ProfileValidator.validate("$valid\nup /tmp/run"))
    @Test fun rejectsUnknownDirectives() = assertNotNull(ProfileValidator.validate("$valid\n--up /tmp/run"))
    @Test fun rejectsExternalCredentials() = assertNotNull(ProfileValidator.validate("$valid\nauth-user-pass /tmp/pass"))
    @Test fun rejectsUnsupportedInteractiveCredentials() = assertNotNull(ProfileValidator.validate("$valid\nauth-user-pass"))
    @Test fun rejectsExternalCertificates() = assertNotNull(ProfileValidator.validate("$valid\nca /tmp/ca.pem"))
    @Test fun rejectsMissingServerValidation() = assertNotNull(ProfileValidator.validate(valid.replace("remote-cert-tls server", "")))
    @Test fun rejectsUnclosedBlock() = assertNotNull(ProfileValidator.validate(valid.replace("</ca>", "")))
    @Test fun acceptsTls13Ciphersuites() = assertNull(ProfileValidator.validate("$valid\ntls-ciphersuites TLS_AES_256_GCM_SHA384"))
}
