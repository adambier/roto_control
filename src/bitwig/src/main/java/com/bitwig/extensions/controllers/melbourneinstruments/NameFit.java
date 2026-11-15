package com.bitwig.extensions.controllers.melbourneinstruments;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Shortens a parameter name to the 12 characters the ROTO displays can show.
 * Common words are abbreviated first ("Reverb Volume" becomes "Reverb Vol").
 * A name that is still too long after that is cut off.
 */
public class NameFit {
    private static final int MAX_LENGTH = 12;
    
    private static final Map<String, String> SHORT_FORMS = Map.ofEntries(
        Map.entry("amount", "Amt"), Map.entry("amplifier", "Amp"), Map.entry("amplitude", "Amp"),
        Map.entry("arpeggiator", "Arp"), Map.entry("attack", "Atk"), Map.entry("brightness", "Bright"),
        Map.entry("compressor", "Comp"), Map.entry("curve", "Crv"), Map.entry("cutoff", "Cut"),
        Map.entry("decay", "Dec"), Map.entry("distortion", "Dist"), Map.entry("envelope", "Env"),
        Map.entry("feedback", "FB"), Map.entry("filter", "Filt"), Map.entry("frequency", "Freq"),
        Map.entry("harmonics", "Harm"), Map.entry("high", "Hi"), Map.entry("keyboard", "Kbd"),
        Map.entry("link", "Lnk"), Map.entry("low", "Lo"), Map.entry("modulation", "Mod"),
        Map.entry("octave", "Oct"), Map.entry("oscillator", "Osc"), Map.entry("parameter", "Param"),
        Map.entry("portamento", "Porta"), Map.entry("position", "Pos"), Map.entry("release", "Rel"),
        Map.entry("resonance", "Res"), Map.entry("reverb", "Rev"), Map.entry("sensitivity", "Sens"),
        Map.entry("sequencer", "Seq"), Map.entry("sustain", "Sus"), Map.entry("threshold", "Thresh"),
        Map.entry("trigger", "Trig"), Map.entry("unison", "Uni"), Map.entry("velocity", "Velo"),
        Map.entry("vibrato", "Vib"), Map.entry("volume", "Vol"), Map.entry("waveform", "Wave"));
    
    private static final Pattern SPACES = Pattern.compile(" +");
    // Some plugins join two words ("AttackCurve").
    private static final Pattern JOINED_WORDS = Pattern.compile("(?<=[a-z])(?=[A-Z])");
    
    public static String fit(final String name) {
        if (name == null) {
            return "";
        }
        final String trimmed = name.trim();
        if (trimmed.length() <= MAX_LENGTH) {
            return trimmed;
        }
        final List<String> words = new ArrayList<>();
        // True where a word followed the one before it without a space.
        final List<Boolean> joined = new ArrayList<>();
        for (final String spacedWord : SPACES.split(trimmed)) {
            boolean first = true;
            for (final String word : JOINED_WORDS.split(spacedWord)) {
                words.add(word);
                joined.add(!first);
                first = false;
            }
        }
        // Work from the last word back. The first words usually name the section.
        for (int i = words.size() - 1; i >= 0 && join(words, joined).length() > MAX_LENGTH; i--) {
            final String shortForm = SHORT_FORMS.get(words.get(i).toLowerCase(Locale.ROOT));
            if (shortForm != null) {
                words.set(i, shortForm);
            }
        }
        final String spaced = join(words, joined);
        if (spaced.length() <= MAX_LENGTH) {
            return spaced;
        }
        final String closedUp = String.join("", words);
        if (closedUp.length() <= MAX_LENGTH && readsWithoutSpaces(words)) {
            return closedUp;
        }
        return spaced.substring(0, MAX_LENGTH).trim();
    }
    
    // Joins the words with a space only where the name had one.
    private static String join(final List<String> words, final List<Boolean> joined) {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < words.size(); i++) {
            if (i > 0 && !joined.get(i)) {
                text.append(' ');
            }
            text.append(words.get(i));
        }
        return text.toString();
    }
    
    // "EnvAmpAtkCrv" can be read without its spaces. "P1hammernoise" and "Osc12" (from "Osc 1 2") cannot.
    private static boolean readsWithoutSpaces(final List<String> words) {
        for (int i = 1; i < words.size(); i++) {
            final char first = words.get(i).charAt(0);
            if (!Character.isUpperCase(first) && !Character.isDigit(first)) {
                return false;
            }
            final String before = words.get(i - 1);
            if (Character.isDigit(first) && Character.isDigit(before.charAt(before.length() - 1))) {
                return false;
            }
        }
        return true;
    }
}
