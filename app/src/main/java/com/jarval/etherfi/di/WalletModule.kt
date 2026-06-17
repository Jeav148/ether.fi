package com.jarval.etherfi.di

import com.jarval.etherfi.wallet.WalletRepository
import com.jarval.etherfi.wallet.internal.StubWalletRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class WalletModule {

    @Binds
    @Singleton
    abstract fun bindWalletRepository(impl: StubWalletRepository): WalletRepository
}
