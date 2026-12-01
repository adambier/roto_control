package com.bitwig.extensions.controllers.melbourneinstruments;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class NameFitTest {
    
    @Test
    void namesThatFitAreUntouched() {
        assertEquals("Cutoff", NameFit.fit("Cutoff"));
        assertEquals("Delay Volume", NameFit.fit("Delay Volume"));
        assertEquals("FXA Dry/Wet", NameFit.fit("FXA Dry/Wet"));
        assertEquals("LowPass fc", NameFit.fit("LowPass fc"));
    }
    
    @Test
    void emptyOrMissingNameGivesEmptyString() {
        assertEquals("", NameFit.fit(null));
        assertEquals("", NameFit.fit(""));
        assertEquals("", NameFit.fit("   "));
    }
    
    @Test
    void abbreviatesFromTheEnd() {
        assertEquals("Reverb Vol", NameFit.fit("Reverb Volume"));
        assertEquals("Reverb Vol", NameFit.fit("  Reverb   Volume  "));
        assertEquals("P1 Bright", NameFit.fit("P1 Brightness"));
        assertEquals("Env Amp Atk", NameFit.fit("Env Amp Attack"));
        assertEquals("Env 2 Rel", NameFit.fit("Env 2 Release"));
        assertEquals("Filter Res", NameFit.fit("Filter Resonance"));
    }
    
    @Test
    void wordsInCapitalsGetShortFormsInCapitals() {
        assertEquals("MASTER VOL X", NameFit.fit("MASTER VOLUME X"));
        assertEquals("CLASSIC/MOD", NameFit.fit("CLASSIC / MODERN"));
    }
    
    @Test
    void closesSpacesFromTheEndOnlyAsNeeded() {
        assertEquals("P1 FXAActive", NameFit.fit("P1 FXA Active"));
        assertEquals("Vol Env Sus4", NameFit.fit("Volume Envelope Sustain 4"));
        assertEquals("Osc1 2Detune", NameFit.fit("Osc 1 2 Detune"));
    }
    
    @Test
    void abbreviatesInsideJoinedWords() {
        assertEquals("EnvAmpAtkCrv", NameFit.fit("Env Amp AttackCurve"));
        assertEquals("EnvAmpRelLnk", NameFit.fit("Env Amp ReleaseLink"));
        assertEquals("masterCoarse", NameFit.fit("masterTuneCoarse"));
    }
    
    @Test
    void dropsVowelsThenLettersButKeepsThreeLetters() {
        assertEquals("Mdl1FrctDnst", NameFit.fit("Modal 1 Friction Density"));
        assertEquals("phsr mix dpt", NameFit.fit("phaser mix depth"));
    }
    
    @Test
    void keepsTheLastWordUnlessItIsAmountOrGain() {
        assertEquals("LyrBFltEnAtk", NameFit.fit("Layer B Filter Env Attack"));
        assertEquals("LinkdFiltLFO", NameFit.fit("Linked Filter LFO Amount"));
        assertEquals("FXATwnAmpOut", NameFit.fit("FXA Twin Amp Output Gain"));
        assertEquals("LyrAFlEnVelo", NameFit.fit("Layer A Filter Env Velocity Amount"));
    }
    
    @Test
    void keepsWordsInCapitalsAtThreeLettersAndOutWhole() {
        assertEquals("FXATwnAmpBri", NameFit.fit("FXA Twin Amp Bright"));
        assertEquals("FXBTwnAmpBri", NameFit.fit("FXB Twin Amp Bright"));
        assertEquals("Smp & HldOut", NameFit.fit("Sample & Hold Output Level"));
    }
    
    @Test
    void cutsWholeWordsAroundModeAndNumbers() {
        assertEquals("Trck1 Pnt1", NameFit.fit("Track1 Point1 Mode"));
        assertEquals("Stp12", NameFit.fit("Step12 Tracking14 Amount"));
        // The first word is cut anyway, or nothing would be left.
        assertEquals("Vc1234567890", NameFit.fit("Voice123456789012 Level"));
    }
    
    @Test
    void neverCutsPartOfModeOrANumber() {
        for (final String name : new String[] {"Track1 Point1 Mode", "Voice10 Slot16 Mode", "Amp Voice7 Output FX10 Gain"}) {
            final String fitted = NameFit.fit(name);
            assertFalse(fitted.endsWith("Mod"), fitted);
            assertFalse(fitted.endsWith("FX1"), fitted);
        }
    }
    
    @Test
    void keepsNumbersAndModeWhole() {
        assertEquals("FX10BL-20Fln", NameFit.fit("FX10 BL-20 Flanger Feedback"));
        assertEquals("PlModeOn/Off", NameFit.fit("Poly Mode On/Off"));
    }
    
    @Test
    void readsUnderscoresAsSpacesInANameThatDoesNotFit() {
        assertEquals("VST PC 10", NameFit.fit("VST_ProgramChange_10"));
        assertEquals("MPE_Slide_1", NameFit.fit("MPE_Slide_1"));
    }
    
    @Test
    void cutsWhatStillDoesNotFit() {
        assertEquals("FXB Comp Out", NameFit.fit("FXB Compressor OutputGain"));
        assertEquals("BCDFGHJKLMNP", NameFit.fit("BCDFGHJKLMNPQRST"));
    }
    
    // The same table is used by Performance Bridge's tests (adambier/performance-bridge).
    @Test
    void sharedExamples() throws IOException {
        final String table;
        try (InputStream in = NameFitTest.class.getResourceAsStream("/name-fit-examples.tsv")) {
            assertNotNull(in);
            // Git on Windows may check the file out with CRLF line endings.
            table = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
        int rows = 0;
        for (final String line : table.split("\n")) {
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            final String[] columns = line.split("\t", -1);
            assertEquals(2, columns.length, line);
            assertEquals(columns[1], NameFit.fit(columns[0]), columns[0]);
            rows++;
        }
        assertEquals(65, rows);
    }
}
