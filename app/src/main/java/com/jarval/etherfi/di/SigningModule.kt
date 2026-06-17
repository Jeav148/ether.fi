package com.jarval.etherfi.di

import com.jarval.etherfi.core.signing.SigningCoordinator
import com.jarval.etherfi.signing.internal.DefaultSigningCoordinator
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SigningModule {

    @Binds
    @Singleton
    abstract fun bindSigningCoordinator(
        impl: DefaultSigningCoordinator,
    ): SigningCoordinator
}
