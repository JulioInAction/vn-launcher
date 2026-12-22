package com.vnlauncher.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CoverSizeTest {

    @Test
    void theDefaultIsTheOldFixedSizeAndHeightsKeepTwoThirds() {
        assertEquals(176, CoverSize.DEFAULT);
        assertEquals(264, CoverSize.height(CoverSize.DEFAULT), "El de siempre: 176 × 264");
        assertEquals(180, CoverSize.height(120));
        assertEquals(390, CoverSize.height(260));
        assertEquals(266, CoverSize.height(177), "265,5 se redondea a píxel entero");
    }

    @Test
    void clampKeepsTheWidthInsideTheLimitsAndRoundsToWholePixels() {
        assertEquals(120, CoverSize.clamp(10));
        assertEquals(120, CoverSize.clamp(-5));
        assertEquals(260, CoverSize.clamp(5000));
        assertEquals(176, CoverSize.clamp(176));
        assertEquals(177, CoverSize.clamp(176.6));
        assertEquals(176, CoverSize.clamp(176.4));
        assertEquals(120, CoverSize.clamp(Double.NEGATIVE_INFINITY));
        assertEquals(260, CoverSize.clamp(Double.POSITIVE_INFINITY));
    }

    @Test
    void stepMovesByEightAndStopsAtTheLimits() {
        assertEquals(184, CoverSize.step(176, 1));
        assertEquals(168, CoverSize.step(176, -1));
        assertEquals(200, CoverSize.step(176, 3));
        assertEquals(260, CoverSize.step(256, 1), "264 se queda en el máximo");
        assertEquals(260, CoverSize.step(260, 5));
        assertEquals(120, CoverSize.step(124, -1));
        assertEquals(120, CoverSize.step(120, -5));
        assertEquals(176, CoverSize.step(176, 0));
        assertEquals(260, CoverSize.step(176, Integer.MAX_VALUE), "Sin desbordar");
        assertEquals(120, CoverSize.step(176, Integer.MIN_VALUE));
    }

    @Test
    void theSavedSettingIsReadOrFallsBackToTheDefault() {
        assertEquals(200, CoverSize.parse("200"));
        assertEquals(120, CoverSize.parse("120"));
        assertEquals(260, CoverSize.parse(" 260 "));
        assertEquals(176, CoverSize.parse(null), "Sin ajuste");
        assertEquals(176, CoverSize.parse(""));
        assertEquals(176, CoverSize.parse("grande"));
        assertEquals(176, CoverSize.parse("200.5"));
        assertEquals(176, CoverSize.parse("119"), "Fuera del rango: el de por defecto");
        assertEquals(176, CoverSize.parse("261"));
        assertEquals(176, CoverSize.parse("99999999999999"), "Un número desmesurado no revienta");
    }

    @Test
    void aMouseWheelNotchIsOneStepAndTrackpadMovesAccumulate() {
        CoverSize.Wheel wheel = new CoverSize.Wheel();
        assertEquals(1, wheel.add(40), "Una muesca hacia arriba");
        assertEquals(-1, wheel.add(-40), "Una hacia abajo");
        assertEquals(2, wheel.add(80));
        assertEquals(0, wheel.add(0));

        // Panel táctil: valores pequeños que suman una muesca
        assertEquals(0, wheel.add(15));
        assertEquals(0, wheel.add(15));
        assertEquals(1, wheel.add(15), "45 en total: una muesca, y sobran 5");
        assertEquals(0, wheel.add(30));
        assertEquals(1, wheel.add(10), "5 + 30 + 10 = 45");

        wheel.reset();
        assertEquals(0, wheel.add(39), "Tras reset no queda nada a medias");
        assertEquals(-1, new CoverSize.Wheel().add(-45));
    }
}
