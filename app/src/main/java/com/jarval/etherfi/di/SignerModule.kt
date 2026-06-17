package com.jarval.etherfi.di

import com.jarval.etherfi.core.signing.Signer
import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.signing.signers.EoaSigner
import com.jarval.etherfi.signing.signers.MockSigner
import com.jarval.etherfi.signing.signers.OtpSigner
import com.jarval.etherfi.signing.signers.PasskeySigner
import com.jarval.etherfi.wallet.WalletRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object SignerModule {

    @Provides
    @SignMethodKey(SignMethod.MOCK)
    @dagger.multibindings.IntoMap
    fun provideMockSigner(): Signer = MockSigner()

    @Provides
    @SignMethodKey(SignMethod.PASSKEY)
    @dagger.multibindings.IntoMap
    fun providePasskeySigner(): Signer = PasskeySigner()

    @Provides
    @SignMethodKey(SignMethod.OTP)
    @dagger.multibindings.IntoMap
    fun provideOtpSigner(): Signer = OtpSigner()

    @Provides
    @SignMethodKey(SignMethod.EOA)
    @dagger.multibindings.IntoMap
    fun provideEoaSigner(walletRepository: WalletRepository): Signer =
        EoaSigner(walletRepository)
}
