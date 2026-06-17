package com.jarval.etherfi.di

import com.jarval.etherfi.core.signing.model.SignMethod
import dagger.MapKey

@MapKey
@Retention(AnnotationRetention.RUNTIME)
annotation class SignMethodKey(val value: SignMethod)
