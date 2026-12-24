package de.drehtuer.nextauth.domain.vault

/** So that tests with the fake show what the real codec does too. */
class FakeVaultCodecTest : VaultCodecContract() {
    override val codec = FakeVaultCodec()
}
