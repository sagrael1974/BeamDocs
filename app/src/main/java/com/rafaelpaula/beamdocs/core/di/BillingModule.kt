package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.core.billing.FakePurchaseManager
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BillingModule {

    @Binds
    @Singleton
    abstract fun bindPurchaseManager(
        fakePurchaseManager: FakePurchaseManager
    ): PurchaseManager
}
