package com.bitwig.extensions.controllers.melbourneinstruments;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Shortens a parameter name to the 12 characters the ROTO displays can show by these steps, in
 * order, stopping at the first that makes it fit:
 * <ol>
 * <li>Words joined without a space ("AttackCurve") are treated as separate words but stay joined.
 * A slash is a word of its own. An underscore is read as a space (a name that fits keeps its
 * underscores).</li>
 * <li>A pair of words is replaced by the one word that stands for both ("Coarse Tune" by
 * "Coarse").</li>
 * <li>Common words are abbreviated, the last first. A word in capitals gets its short form in
 * capitals.</li>
 * <li>Spaces around a slash are closed up, then spaces before a capital or a digit, one at a time
 * from the end, never between two digits.</li>
 * <li>Lowercase vowels are dropped from the longest word, its last vowel first, never a word's
 * first letter.</li>
 * <li>The longest word is shortened from its end, unless it ends in a digit.</li>
 * <li>If the last word would still be lost, steps 5 and 6 are done again from where step 4 left the
 * name, this time letting every word but the last go down to 2 letters, short forms included, but
 * not a word in capitals ("FXA"). That is kept if it saves the last word. A last word "Amount" or
 * "Gain" is dropped instead, and the rest fitted as a name of its own.</li>
 * <li>The end is cut off. If the cut leaves fewer than 3 letters of a word at the end, those
 * letters are dropped. So is a slash left at the end. Where only whole words are left, their
 * spaces are put back as far as they fit.</li>
 * </ol>
 * Otherwise a short form, from the list or already in the name (e.g., "Amp"), loses no letters in
 * steps 5 and 6, and no word is made shorter than 3 letters by them. "Mode" and "Out" are never
 * shortened, and the cut never falls between two digits, except in the first word.
 * The examples in src/test/resources/name-fit-examples.tsv show the result.
 */
public class NameFit {
    private static final int MAX_LENGTH = 12;
    private static final int SHORTEST_WORD = 3;
    // The fewest letters a word before the last keeps in step 7, to save the last word.
    private static final int SHORTEST_WORD_BEFORE_THE_LAST = 2;

    private static final Map<String, String> SHORT_FORMS = Map.ofEntries(
        Map.entry("amount", "Amt"), Map.entry("amplifier", "Amp"), Map.entry("amplitude", "Amp"),
        Map.entry("arpeggiator", "Arp"), Map.entry("attack", "Atk"), Map.entry("brightness", "Bright"),
        Map.entry("compressor", "Comp"), Map.entry("curve", "Crv"), Map.entry("cutoff", "Cut"),
        Map.entry("decay", "Dec"), Map.entry("distortion", "Dist"), Map.entry("envelope", "Env"),
        Map.entry("feedback", "FB"), Map.entry("filter", "Filt"), Map.entry("frequency", "Freq"),
        Map.entry("harmonic", "Harm"), Map.entry("harmonics", "Harm"), Map.entry("high", "Hi"),
        Map.entry("input", "In"), Map.entry("keyboard", "Kbd"), Map.entry("link", "Lnk"),
        Map.entry("low", "Lo"), Map.entry("modern", "Mod"), Map.entry("modulation", "Mod"),
        Map.entry("octave", "Oct"), Map.entry("oscillator", "Osc"), Map.entry("output", "Out"),
        Map.entry("parameter", "Param"), Map.entry("polyphony", "Poly"), Map.entry("portamento", "Porta"),
        Map.entry("position", "Pos"), Map.entry("release", "Rel"), Map.entry("resonance", "Res"),
        Map.entry("reverb", "Rev"), Map.entry("semitone", "Semi"), Map.entry("sensitivity", "Sens"),
        Map.entry("sequencer", "Seq"), Map.entry("sustain", "Sus"), Map.entry("threshold", "Thresh"),
        Map.entry("trigger", "Trig"), Map.entry("unison", "Uni"), Map.entry("velocity", "Velo"),
        Map.entry("vibrato", "Vib"), Map.entry("volume", "Vol"), Map.entry("waveform", "Wave"));

    // Two words, in lowercase and separated by a space, and the one word that stands for both.
    private static final Map<String, String> PHRASE_SHORT_FORMS = Map.of(
        "coarse tune", "Coarse", "fine tune", "Fine", "tune coarse", "Coarse", "tune fine", "Fine",
        "program change", "PC");

    // Never shortened: "Mode" would become "Mod", the short form of "Modern" and "Modulation", and
    // "Out" would become "Ot".
    private static final Set<String> WHOLE_WORDS = Set.of("mode", "out");

    // Last words that are dropped, rather than the words before them shortened further, when a name
    // doesn't fit otherwise.
    private static final Set<String> DROPPABLE_LAST_WORDS = Set.of("amount", "amt", "gain");

    private static final Set<String> SHORT_FORM_SET = new HashSet<>();

    static {
        for (final String shortForm : SHORT_FORMS.values()) {
            SHORT_FORM_SET.add(shortForm.toLowerCase(Locale.ROOT));
        }
    }

    private static final String VOWELS = "aeiou";

    // One word of a name as it is being shortened.
    private static final class Word {
        String text;
        // What the word was in the name.
        String original;
        // Whether a space stands before it, and whether one stood before it in the name.
        boolean spaced;
        final boolean spacedInName;
        // A short form: it loses no letters when vowels are dropped or words are trimmed, except in
        // step 7.
        boolean fixed;
        // Never shortened, not even in step 7 or by the cut.
        boolean whole;

        Word(final String text, final boolean spaced) {
            this.text = text;
            this.original = text;
            this.spaced = spaced;
            this.spacedInName = spaced;
        }

        Word(final Word other) {
            this.text = other.text;
            this.original = other.original;
            this.spaced = other.spaced;
            this.spacedInName = other.spacedInName;
            this.fixed = other.fixed;
            this.whole = other.whole;
        }
    }

    public static String fit(final String name) {
        if (name == null) {
            return "";
        }
        // When fitting shortens a word, the fitting starts again with that word in its short form,
        // and repeats until nothing changes (four times at most). That lets the spaces around the
        // word be closed up.
        Map<String, String> shared = new HashMap<>();
        String fitted = "";
        for (int pass = 0; pass < 4; pass++) {
            final Map<String, String> found = new HashMap<>();
            fitted = fit(name, shared, found);
            if (found.equals(shared)) {
                break;
            }
            shared = found;
        }
        return fitted;
    }

    private static String fit(final String name, final Map<String, String> shared, final Map<String, String> found) {
        // A name that fits is left as it is, but for spaces at its ends and runs of spaces.
        final String plain = String.join(" ", name.trim().split(" +"));
        if (plain.length() <= MAX_LENGTH) {
            return plain;
        }
        final List<Word> words = words(name);
        if (words.isEmpty()) {
            return "";
        }
        for (final Word word : words) {
            final String key = word.text.toLowerCase(Locale.ROOT);
            word.fixed = WHOLE_WORDS.contains(key) || SHORT_FORM_SET.contains(key);
        }
        for (int i = 0; i + 1 < words.size(); i++) {
            final String pair = (words.get(i).text + " " + words.get(i + 1).text).toLowerCase(Locale.ROOT);
            final String shortForm = PHRASE_SHORT_FORMS.get(pair);
            if (shortForm != null) {
                final Word word = words.get(i);
                word.text = shortFormFor(shortForm, word.text);
                word.original = word.original + " " + words.get(i + 1).original;
                word.fixed = true;
                words.remove(i + 1);
            }
        }
        // Work from the last word back. The first words usually name the section.
        for (int i = words.size() - 1; i >= 0 && text(words).length() > MAX_LENGTH; i--) {
            final Word word = words.get(i);
            final String shortForm = SHORT_FORMS.get(word.text.toLowerCase(Locale.ROOT));
            final String sharedForm = shared.get(word.text.toLowerCase(Locale.ROOT));
            if (!word.fixed && shortForm != null) {
                word.text = shortFormFor(shortForm, word.text);
                word.fixed = true;
            } else if (!word.fixed && sharedForm != null) {
                word.text = sharedForm;
            }
        }
        for (final Word word : words) {
            word.whole = WHOLE_WORDS.contains(word.text.toLowerCase(Locale.ROOT));
        }
        final Squeezed squeezed = squeeze(words);
        for (final Word word : squeezed.words) {
            if (!word.text.equals(word.original)) {
                final String key = word.original.toLowerCase(Locale.ROOT);
                final String known = found.get(key);
                if (known == null || known.length() > word.text.length()) {
                    found.put(key, word.text);
                }
            }
        }
        return squeezed.text;
    }
    
    // A name's words as shortened, and the text they make.
    private static final class Squeezed {
        final List<Word> words;
        final String text;
        
        Squeezed(final List<Word> words, final String text) {
            this.words = words;
            this.text = text;
        }
    }
    
    // Steps 4 to 8: closes up spaces, drops vowels, shortens the longest word, and, if the last word
    // would be lost, drops it if it is "Amount" or "Gain" or else tries again letting the words
    // before it go shorter; cuts only if that is not enough.
    private static Squeezed squeeze(final List<Word> words) {
        final List<Word> unclosed = copy(words);
        if (closeSpaces(words)) {
            return new Squeezed(words, text(words));
        }
        final List<Word> start = copy(words);
        shorten(words, false);
        final Cut first = cut(words);
        if (first.keptAll) {
            return new Squeezed(words, first.text);
        }
        final Word last = start.get(start.size() - 1);
        if (DROPPABLE_LAST_WORDS.contains(last.original.toLowerCase(Locale.ROOT)) && unclosed.size() > 1) {
            // "Amount" or "Gain" at the end is dropped, and the rest fitted as a name of its own.
            return squeeze(new ArrayList<>(unclosed.subList(0, unclosed.size() - 1)));
        }
        final List<Word> again = copy(start);
        shorten(again, true);
        // The words keep their forms from steps 5 and 6, so that the next pass doesn't start from the
        // shorter forms of step 7.
        return new Squeezed(words, text(again).length() <= MAX_LENGTH ? text(again) : first.text);
    }
    
    private static List<Word> copy(final List<Word> words) {
        final List<Word> copy = new ArrayList<>();
        for (final Word word : words) {
            copy.add(new Word(word));
        }
        return copy;
    }

    // Steps 5 and 6, or step 7 with savingTheLast: drops vowels, then shortens the longest word from
    // its end, until the words fit or no word can lose more.
    private static void shorten(final List<Word> words, final boolean savingTheLast) {
        final int last = words.size() - 1;
        while (text(words).length() > MAX_LENGTH) {
            // The longest word that still has a vowel to give; of equals, the last.
            int best = -1;
            int bestAt = -1;
            for (int i = 0; i < words.size(); i++) {
                if (!mayShorten(words, i, last, savingTheLast)) {
                    continue;
                }
                final Word word = words.get(i);
                final int at = lastVowel(word.text);
                if (at > 0 && (best < 0 || word.text.length() >= words.get(best).text.length())) {
                    best = i;
                    bestAt = at;
                }
            }
            if (best < 0) {
                break;
            }
            final Word word = words.get(best);
            word.text = word.text.substring(0, bestAt) + word.text.substring(bestAt + 1);
        }
        while (text(words).length() > MAX_LENGTH) {
            // The longest word that may be shortened and doesn't end in a digit; of equals, the
            // last. Shortening "FX10" would make it "FX1".
            int longest = -1;
            for (int i = 0; i < words.size(); i++) {
                final Word word = words.get(i);
                if (mayShorten(words, i, last, savingTheLast)
                    && !Character.isDigit(word.text.charAt(word.text.length() - 1))
                    && (longest < 0 || word.text.length() >= words.get(longest).text.length())) {
                    longest = i;
                }
            }
            if (longest < 0) {
                break;
            }
            final Word word = words.get(longest);
            word.text = word.text.substring(0, word.text.length() - 1);
        }
    }

    private static boolean mayShorten(final List<Word> words, final int i, final int last,
        final boolean savingTheLast) {
        final Word word = words.get(i);
        final boolean beforeTheLast = savingTheLast && i != last;
        // A word in capitals ("FXA", "LFO") keeps 3 letters in step 7 too, or "FXA" and "FXB" would
        // both be "FX".
        final boolean capitals = word.text.chars().noneMatch(Character::isLowerCase);
        final int shortest = beforeTheLast && !capitals ? SHORTEST_WORD_BEFORE_THE_LAST : SHORTEST_WORD;
        return !word.whole && (!word.fixed || beforeTheLast) && word.text.length() > shortest;
    }

    // The words of a name, with joined words ("AttackCurve") and slashes taken apart and underscores
    // read as spaces.
    private static List<Word> words(final String name) {
        final List<Word> words = new ArrayList<>();
        for (final String spaced : name.trim().split("[ _]+")) {
            final StringBuilder part = new StringBuilder();
            boolean first = true;
            for (int i = 0; i < spaced.length(); i++) {
                final char character = spaced.charAt(i);
                final boolean joinedWord = part.length() > 0 && Character.isLowerCase(part.charAt(part.length() - 1))
                    && Character.isUpperCase(character);
                final boolean slash = character == '/' || "/".contentEquals(part);
                if (part.length() > 0 && (joinedWord || slash)) {
                    words.add(new Word(part.toString(), first));
                    part.setLength(0);
                    first = false;
                }
                part.append(character);
            }
            if (part.length() > 0) {
                words.add(new Word(part.toString(), first));
            }
        }
        return words;
    }

    private static String text(final List<Word> words) {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < words.size(); i++) {
            if (i > 0 && words.get(i).spaced) {
                text.append(' ');
            }
            text.append(words.get(i).text);
        }
        return text.toString();
    }

    // The short form, in capitals if the word is in capitals ("MODERN" is; "Modern" and "A1" are not).
    private static String shortFormFor(final String shortForm, final String word) {
        int letters = 0;
        for (int i = 0; i < word.length(); i++) {
            final char character = word.charAt(i);
            if (Character.isLowerCase(character)) {
                return shortForm;
            }
            if (Character.isLetter(character)) {
                letters++;
            }
        }
        return letters > 1 ? shortForm.toUpperCase(Locale.ROOT) : shortForm;
    }

    // The last lowercase vowel after the first letter, or -1.
    private static int lastVowel(final String word) {
        for (int i = word.length() - 1; i > 0; i--) {
            if (VOWELS.indexOf(word.charAt(i)) >= 0) {
                return i;
            }
        }
        return -1;
    }

    // Closes up spaces around a slash, then before capitals and digits, one at a time from the end,
    // until the words fit. Returns whether they fit.
    private static boolean closeSpaces(final List<Word> words) {
        if (text(words).length() <= MAX_LENGTH) {
            return true;
        }
        for (int i = words.size() - 1; i >= 0; i--) {
            if (words.get(i).text.equals("/")) {
                words.get(i).spaced = false;
                if (i + 1 < words.size()) {
                    words.get(i + 1).spaced = false;
                }
                if (text(words).length() <= MAX_LENGTH) {
                    return true;
                }
            }
        }
        for (int i = words.size() - 1; i > 0; i--) {
            final Word word = words.get(i);
            if (!word.spaced) {
                continue;
            }
            final char first = word.text.charAt(0);
            final String before = words.get(i - 1).text;
            final char last = before.charAt(before.length() - 1);
            if ((Character.isUpperCase(first) || Character.isDigit(first))
                && Character.isLetterOrDigit(last) && !(Character.isDigit(first) && Character.isDigit(last))) {
                word.spaced = false;
                if (text(words).length() <= MAX_LENGTH) {
                    return true;
                }
            }
        }
        return false;
    }

    // The text after step 8, and whether every word was kept whole.
    private static final class Cut {
        final String text;
        final boolean keptAll;
        
        Cut(final String text, final boolean keptAll) {
            this.text = text;
            this.keptAll = keptAll;
        }
    }
    
    // Step 8: the words cut at 12 characters, without a part of a word shorter than 3 letters at the
    // end. Where only whole words are left, their spaces are put back as far as they fit.
    private static Cut cut(final List<Word> words) {
        if (text(words).length() <= MAX_LENGTH) {
            return new Cut(text(words), true);
        }
        final StringBuilder result = new StringBuilder();
        int kept = 0;
        for (int i = 0; i < words.size(); i++) {
            final Word word = words.get(i);
            final String space = i > 0 && word.spaced ? " " : "";
            if (result.length() + space.length() + word.text.length() <= MAX_LENGTH) {
                result.append(space).append(word.text);
                kept++;
                continue;
            }
            final int room = MAX_LENGTH - result.length() - space.length();
            // Never a part of "Mode" or "Out", and never a cut between two digits ("FX10" to "FX1"),
            // unless it is the first word: then there would be nothing.
            final boolean inNumber = room > 0 && room < word.text.length()
                && Character.isDigit(word.text.charAt(room - 1)) && Character.isDigit(word.text.charAt(room));
            if (room > 0 && room >= Math.min(SHORTEST_WORD, word.text.length())
                && ((!word.whole && !inNumber) || kept == 0)) {
                return new Cut(result.append(space).append(word.text, 0, room).toString(), false);
            }
            break;
        }
        // A slash left at the end without the word after it is dropped too.
        while (kept > 0 && words.get(kept - 1).text.equals("/")) {
            kept--;
        }
        final List<Word> whole = copy(words.subList(0, kept));
        // As they stand, the kept words fit: that is the result if their spaces can't be put back.
        final String asTheyStand = text(whole);
        for (final Word word : whole) {
            word.spaced = word.spacedInName;
        }
        return new Cut(closeSpaces(whole) ? text(whole) : asTheyStand, false);
    }
}
