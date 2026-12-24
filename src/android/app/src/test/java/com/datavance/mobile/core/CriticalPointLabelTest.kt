package com.datavance.mobile.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CriticalPointLabelTest {
    // The texts below are the ones facade_test.cpp checks in the C++ output.
    @Test
    fun maximumFromCore() = assertEquals("Ponto de máximo", criticalPointLabel("Ponto de Maximo"))

    @Test
    fun minimumFromCore() = assertEquals("Ponto de mínimo", criticalPointLabel("Ponto de Minimo"))
}
