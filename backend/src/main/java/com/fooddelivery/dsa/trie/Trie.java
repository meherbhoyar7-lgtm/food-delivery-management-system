package com.fooddelivery.dsa.trie;

import com.fooddelivery.dsa.map.CustomHashMap;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Custom prefix tree (Trie) implemented from scratch for fast prefix-based restaurant and food search.
 * Uses {@link CustomHashMap} internally for character transitions, per-node entries, and inverted
 * entry-to-terms tracking without delegating to built-in Java collection implementations.
 *
 * <p>{@link #size()} reports the number of unique indexed record identifiers ({@code entryId}s)
 * currently stored in this Trie.</p>
 *
 * @param <T> associated searchable record/payload type
 */
public class Trie<T> {

    private static final class TrieNode<T> {
        private final CustomHashMap<Character, TrieNode<T>> children = new CustomHashMap<>(8);
        private final CustomHashMap<String, T> entries = new CustomHashMap<>(4);
        private boolean endOfWord;
    }

    private final TrieNode<T> root = new TrieNode<>();
    private final CustomHashMap<String, T> indexedRecords = new CustomHashMap<>();
    private final CustomHashMap<String, CustomHashMap<String, Boolean>> entryTerms = new CustomHashMap<>();

    /**
     * Inserts or updates a normalized term associated with a unique entry identifier and payload.
     */
    public void insert(String term, String entryId, T payload) {
        if (term == null || term.isBlank() || entryId == null || entryId.isBlank()) {
            throw new IllegalArgumentException("term and entryId must not be blank");
        }
        Objects.requireNonNull(payload, "payload must not be null");

        String normalized = normalize(term);
        if (normalized.isEmpty()) {
            return;
        }

        insertSingleNormalizedTerm(normalized, entryId, payload);
        refreshTrackedPayloads(entryId, payload);
    }

    /**
     * Indexes both the full normalized phrase and each whitespace/punctuation-delimited token
     * for {@code entryId}, tracking every normalized term created for that record.
     */
    public void insertSearchableText(String text, String entryId, T payload) {
        if (text == null || text.isBlank() || entryId == null || entryId.isBlank()) {
            throw new IllegalArgumentException("text and entryId must not be blank");
        }
        Objects.requireNonNull(payload, "payload must not be null");

        String normalized = normalize(text);
        if (normalized.isEmpty()) {
            return;
        }

        insertSingleNormalizedTerm(normalized, entryId, payload);

        String[] tokens = normalized.split("[\\s\\-_,.]+");
        for (String token : tokens) {
            if (!token.isEmpty()) {
                insertSingleNormalizedTerm(token, entryId, payload);
            }
        }
        refreshTrackedPayloads(entryId, payload);
    }

    /**
     * Checks whether an exact term exists in the Trie.
     */
    public boolean containsExact(String term) {
        TrieNode<T> node = traverse(term);
        return node != null && node.endOfWord && !node.entries.isEmpty();
    }

    /**
     * Checks whether any indexed term begins with the given prefix.
     */
    public boolean startsWith(String prefix) {
        return traverse(prefix) != null;
    }

    /**
     * Checks whether the given entry identifier currently has at least one indexed term.
     */
    public boolean containsEntry(String entryId) {
        if (entryId == null || entryId.isBlank()) {
            return false;
        }
        return indexedRecords.containsKey(entryId);
    }

    /**
     * Returns exact matches for a complete term.
     */
    public List<T> searchExact(String term) {
        TrieNode<T> node = traverse(term);
        if (node == null || !node.endOfWord || node.entries.isEmpty()) {
            return Collections.emptyList();
        }
        Object[] rawValues = node.entries.valuesToArray();
        return toTypedList(rawValues, rawValues.length);
    }

    /**
     * Returns up to {@code limit} unique payloads matching the given prefix.
     */
    public List<T> searchByPrefix(String prefix, int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive");
        }
        TrieNode<T> prefixNode = traverse(prefix);
        if (prefixNode == null) {
            return Collections.emptyList();
        }

        CustomHashMap<String, Boolean> seenIds = new CustomHashMap<>();
        Object[] results = new Object[limit];
        int[] count = new int[1];

        collectSubtree(prefixNode, seenIds, results, count, limit);
        return toTypedList(results, count[0]);
    }

    /**
     * Removes {@code entryId} from a single term and prunes empty Trie branches.
     * If no indexed terms remain for {@code entryId}, the unique record tracking is also cleared.
     */
    public boolean remove(String term, String entryId) {
        if (term == null || term.isBlank() || entryId == null || entryId.isBlank()) {
            return false;
        }
        String normalized = normalize(term);
        if (normalized.isEmpty()) {
            return false;
        }
        boolean removed = removeRecursive(root, normalized, 0, entryId);
        if (!removed) {
            return false;
        }

        CustomHashMap<String, Boolean> terms = entryTerms.get(entryId);
        if (terms != null) {
            terms.remove(normalized);
            if (terms.isEmpty()) {
                entryTerms.remove(entryId);
                indexedRecords.remove(entryId);
            }
        }
        return true;
    }

    /**
     * Removes {@code entryId} from every term and token indexed for it, updates all tracking maps,
     * and prunes empty branches across the Trie.
     */
    public boolean removeByEntryId(String entryId) {
        if (entryId == null || entryId.isBlank()) {
            return false;
        }
        CustomHashMap<String, Boolean> terms = entryTerms.get(entryId);
        if (terms == null || terms.isEmpty()) {
            return false;
        }

        Object[] termKeys = terms.keysToArray();
        boolean removedAny = false;
        for (Object termObj : termKeys) {
            String term = (String) termObj;
            if (removeRecursive(root, term, 0, entryId)) {
                removedAny = true;
            }
        }

        entryTerms.remove(entryId);
        indexedRecords.remove(entryId);
        return removedAny;
    }

    /**
     * Removes all indexed entries and resets the Trie to an empty state.
     */
    public void clear() {
        root.children.clear();
        root.entries.clear();
        root.endOfWord = false;
        indexedRecords.clear();
        entryTerms.clear();
    }

    /**
     * Returns the number of unique indexed record IDs ({@code entryId}s) stored in this Trie.
     */
    public int size() {
        return indexedRecords.size();
    }

    /**
     * Returns the number of distinct normalized terms currently tracked for {@code entryId}.
     */
    public int trackedTermCount(String entryId) {
        if (entryId == null || entryId.isBlank()) {
            return 0;
        }
        CustomHashMap<String, Boolean> terms = entryTerms.get(entryId);
        return terms != null ? terms.size() : 0;
    }

    public boolean isEmpty() {
        return indexedRecords.isEmpty();
    }

    private void insertSingleNormalizedTerm(String normalizedTerm, String entryId, T payload) {
        TrieNode<T> current = root;
        for (int i = 0; i < normalizedTerm.length(); i++) {
            char ch = normalizedTerm.charAt(i);
            TrieNode<T> next = current.children.get(ch);
            if (next == null) {
                next = new TrieNode<>();
                current.children.put(ch, next);
            }
            current = next;
        }

        current.endOfWord = true;
        current.entries.put(entryId, payload);

        CustomHashMap<String, Boolean> terms = entryTerms.get(entryId);
        if (terms == null) {
            terms = new CustomHashMap<>(4);
            entryTerms.put(entryId, terms);
        }
        terms.put(normalizedTerm, Boolean.TRUE);
        indexedRecords.put(entryId, payload);
    }

    private void refreshTrackedPayloads(String entryId, T payload) {
        CustomHashMap<String, Boolean> terms = entryTerms.get(entryId);
        if (terms == null || terms.size() <= 1) {
            return;
        }
        Object[] termKeys = terms.keysToArray();
        for (Object termObj : termKeys) {
            TrieNode<T> node = traverseExactNormalized((String) termObj);
            if (node != null && node.entries.containsKey(entryId)) {
                node.entries.put(entryId, payload);
            }
        }
    }

    private void collectSubtree(
            TrieNode<T> node,
            CustomHashMap<String, Boolean> seenIds,
            Object[] results,
            int[] count,
            int limit
    ) {
        if (node == null || count[0] >= limit) {
            return;
        }

        if (node.endOfWord && !node.entries.isEmpty()) {
            Object[] ids = node.entries.keysToArray();
            for (Object idObj : ids) {
                if (count[0] >= limit) {
                    return;
                }
                String entryId = (String) idObj;
                if (!seenIds.containsKey(entryId)) {
                    seenIds.put(entryId, Boolean.TRUE);
                    results[count[0]++] = node.entries.get(entryId);
                }
            }
        }

        Object[] childKeys = node.children.keysToArray();
        sortCharsAscending(childKeys);
        for (Object keyObj : childKeys) {
            if (count[0] >= limit) {
                return;
            }
            collectSubtree(node.children.get((Character) keyObj), seenIds, results, count, limit);
        }
    }

    private boolean removeRecursive(TrieNode<T> current, String term, int depth, String entryId) {
        if (depth == term.length()) {
            T removed = current.entries.remove(entryId);
            if (removed == null) {
                return false;
            }
            if (current.entries.isEmpty()) {
                current.endOfWord = false;
            }
            return true;
        }

        char ch = term.charAt(depth);
        TrieNode<T> child = current.children.get(ch);
        if (child == null) {
            return false;
        }

        boolean removed = removeRecursive(child, term, depth + 1, entryId);
        if (removed && !child.endOfWord && child.entries.isEmpty() && child.children.isEmpty()) {
            current.children.remove(ch);
        }
        return removed;
    }

    private TrieNode<T> traverse(String rawPrefix) {
        if (rawPrefix == null || rawPrefix.isBlank()) {
            return null;
        }
        String normalized = normalize(rawPrefix);
        if (normalized.isEmpty()) {
            return null;
        }
        return traverseExactNormalized(normalized);
    }

    private TrieNode<T> traverseExactNormalized(String normalized) {
        TrieNode<T> current = root;
        for (int i = 0; i < normalized.length(); i++) {
            current = current.children.get(normalized.charAt(i));
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    private static String normalize(String input) {
        return input.trim().toLowerCase(Locale.ROOT);
    }

    private static void sortCharsAscending(Object[] chars) {
        for (int i = 1; i < chars.length; i++) {
            Character key = (Character) chars[i];
            int j = i - 1;
            while (j >= 0 && ((Character) chars[j]).compareTo(key) > 0) {
                chars[j + 1] = chars[j];
                j--;
            }
            chars[j + 1] = key;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> toTypedList(Object[] source, int length) {
        T[] exact = (T[]) new Object[length];
        System.arraycopy(source, 0, exact, 0, length);
        return List.of(exact);
    }
}
