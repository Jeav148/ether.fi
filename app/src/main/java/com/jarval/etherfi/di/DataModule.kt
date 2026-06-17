package com.jarval.etherfi.di

import com.jarval.etherfi.data.MockQuotationRepository
import com.jarval.etherfi.data.MockTransactionRepository
import com.jarval.etherfi.data.QuotationRepository
import com.jarval.etherfi.data.TransactionRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    abstract fun bindQuotationRepository(impl: MockQuotationRepository): QuotationRepository

    @Binds
    abstract fun bindTransactionRepository(impl: MockTransactionRepository): TransactionRepository

    companion object {
        @Provides
        fun provideClock(): Clock = Clock.systemUTC()
    }
}
