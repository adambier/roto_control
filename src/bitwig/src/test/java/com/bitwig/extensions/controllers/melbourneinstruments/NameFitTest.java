package com.bitwig.extensions.controllers.melbourneinstruments;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    void dropsSpacesIfThatIsEnough() {
        assertEquals("EnvAmpAtkCrv", NameFit.fit("Env Amp Attack Curve"));
        assertEquals("P1Brilliance", NameFit.fit("P1 Brilliance"));
        assertEquals("KbdVeloSens", NameFit.fit("Keyboard Velocity Sensitivity"));
    }
    
    @Test
    void keepsNumbersApart() {
        assertEquals("Osc 1 2 Detu", NameFit.fit("Osc 1 2 Detune"));
        assertEquals("Osc12Detune", NameFit.fit("Osc 12 Detune"));
    }
    
    @Test
    void abbreviatesInsideJoinedWords() {
        assertEquals("EnvAmpAtkCrv", NameFit.fit("Env Amp AttackCurve"));
        assertEquals("EnvAmpRelLnk", NameFit.fit("Env Amp ReleaseLink"));
    }
    
    @Test
    void joinedWordsStayJoined() {
        assertEquals("masterTuneCo", NameFit.fit("masterTuneCoarse"));
        assertEquals("masterTuneFi", NameFit.fit("masterTuneFine"));
        assertEquals("Filt Cut kHz", NameFit.fit("Filter Cutoff kHz"));
    }
    
    @Test
    void cutsWhatStillDoesNotFit() {
        assertEquals("P1 Hammer No", NameFit.fit("P1 Hammer Noise"));
        assertEquals("P1 Lo Shelf", NameFit.fit("P1 Low Shelf Gain"));
        assertEquals("P1 Hi Shelf", NameFit.fit("P1 High Shelf Gain"));
        assertEquals("ABCDEFGHIJKL", NameFit.fit("ABCDEFGHIJKLM"));
    }
}
