package com.fooddelivery.dsa.trie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TrieTest {

    private Trie<String> trie;

    @BeforeEach
    void setUp() {
        trie = new Trie<>();
    }

    @Test
    void insertExactSearchAndStartsWithAreCaseInsensitive() {
        trie.insert("Chicken Biryani", "item-1", "Chicken Biryani");
        trie.insert("Chicken Tikka", "item-2", "Chicken Tikka");
        trie.insert("Paneer Butter Masala", "item-3", "Paneer Butter Masala");

        assertThat(trie.size()).isEqualTo(3);
        assertThat(trie.containsExact("chicken biryani")).isTrue();
        assertThat(trie.containsExact("chicken")).isFalse();
        assertThat(trie.startsWith("CHICK")).isTrue();
        assertThat(trie.startsWith("pizza")).isFalse();

        assertThat(trie.searchExact("CHICKEN BIRYANI")).containsExactly("Chicken Biryani");
        assertThat(trie.searchByPrefix("chi", 10))
                .containsExactlyInAnyOrder("Chicken Biryani", "Chicken Tikka");
    }

    @Test
    void repeatedInsertionOfSameIdDoesNotDuplicateResultsOrInflateCount() {
        trie.insertSearchableText("Hyderabadi Chicken Biryani", "item-1", "Hyderabadi Chicken Biryani v1");
        trie.insertSearchableText("Hyderabadi Chicken Biryani", "item-1", "Hyderabadi Chicken Biryani v2");
        trie.insert("Biryani", "item-1", "Hyderabadi Chicken Biryani v2");

        // size() tracks unique entry IDs, not term-entry edges
        assertThat(trie.size()).isEqualTo(1);
        assertThat(trie.trackedTermCount("item-1")).isEqualTo(4);
        assertThat(trie.searchByPrefix("bir", 10)).containsExactly("Hyderabadi Chicken Biryani v2");
        assertThat(trie.searchByPrefix("hyd", 10)).containsExactly("Hyderabadi Chicken Biryani v2");
        assertThat(trie.searchExact("chicken")).containsExactly("Hyderabadi Chicken Biryani v2");
    }

    @Test
    void removeByEntryIdCleansUpAllMultiWordTokensWithoutAffectingOtherEntries() {
        trie.insertSearchableText("Hyderabadi Chicken Biryani", "item-1", "Hyderabadi Chicken Biryani");
        trie.insertSearchableText("Hyderabadi Paneer Biryani", "item-2", "Hyderabadi Paneer Biryani");
        trie.insertSearchableText("Spice Garden Kitchen", "rest-1", "Spice Garden Kitchen");

        assertThat(trie.size()).isEqualTo(3);
        assertThat(trie.searchByPrefix("bir", 10))
                .containsExactlyInAnyOrder("Hyderabadi Chicken Biryani", "Hyderabadi Paneer Biryani");

        assertThat(trie.removeByEntryId("item-1")).isTrue();
        assertThat(trie.removeByEntryId("item-1")).isFalse();

        assertThat(trie.size()).isEqualTo(2);
        assertThat(trie.containsEntry("item-1")).isFalse();
        assertThat(trie.trackedTermCount("item-1")).isZero();
        assertThat(trie.containsEntry("item-2")).isTrue();

        // Unique tokens of item-1 are pruned completely
        assertThat(trie.startsWith("chick")).isFalse();
        assertThat(trie.startsWith("hyderabadi c")).isFalse();
        assertThat(trie.searchByPrefix("chick", 10)).isEmpty();

        // Shared tokens and other entries remain fully searchable
        assertThat(trie.searchByPrefix("bir", 10)).containsExactly("Hyderabadi Paneer Biryani");
        assertThat(trie.searchByPrefix("hyder", 10)).containsExactly("Hyderabadi Paneer Biryani");
        assertThat(trie.searchByPrefix("kit", 10)).containsExactly("Spice Garden Kitchen");

        // Removing remaining entries empties the Trie and prunes all branches
        assertThat(trie.removeByEntryId("item-2")).isTrue();
        assertThat(trie.removeByEntryId("rest-1")).isTrue();
        assertThat(trie.isEmpty()).isTrue();
        assertThat(trie.size()).isZero();
        assertThat(trie.startsWith("h")).isFalse();
        assertThat(trie.startsWith("b")).isFalse();
        assertThat(trie.startsWith("s")).isFalse();
    }

    @Test
    void singleTermRemoveUpdatesTrackingOnlyWhenLastTermIsRemoved() {
        trie.insert("Biryani", "item-1", "Biryani");
        trie.insert("Special Biryani", "item-1", "Biryani");
        trie.insert("Biryani Bowl", "item-2", "Biryani Bowl");

        assertThat(trie.size()).isEqualTo(2);
        assertThat(trie.remove("biryani", "item-1")).isTrue();

        // item-1 still has "special biryani", so unique count remains 2
        assertThat(trie.size()).isEqualTo(2);
        assertThat(trie.containsEntry("item-1")).isTrue();
        assertThat(trie.containsExact("biryani")).isFalse();
        assertThat(trie.searchByPrefix("bir", 10)).containsExactly("Biryani Bowl");
        assertThat(trie.searchByPrefix("spe", 10)).containsExactly("Biryani");

        assertThat(trie.remove("special biryani", "item-1")).isTrue();
        assertThat(trie.size()).isEqualTo(1);
        assertThat(trie.containsEntry("item-1")).isFalse();
        assertThat(trie.startsWith("spe")).isFalse();
    }

    @Test
    void guardsInvalidInputsAndClearResetsState() {
        assertThatThrownBy(() -> trie.insert("", "id-1", "val"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> trie.insertSearchableText("   ", "id-1", "val"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> trie.insert("biryani", "id-1", null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> trie.searchByPrefix("abc", 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(trie.searchByPrefix(null, 5)).isEmpty();
        assertThat(trie.removeByEntryId(null)).isFalse();

        trie.insertSearchableText("Masala Dosa", "item-1", "Masala Dosa");
        trie.clear();
        assertThat(trie.isEmpty()).isTrue();
        assertThat(trie.size()).isZero();
        assertThat(trie.searchByPrefix("mas", 5)).isEmpty();
    }
}
