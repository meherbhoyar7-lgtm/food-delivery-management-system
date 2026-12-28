package com.fooddelivery.dsa.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Objects;
import org.junit.jupiter.api.Test;

class CustomHashMapTest {

    /**
     * Key type whose hashCode intentionally collides (and shares spread hash with null = 0 when hashCode == 0).
     */
    private static final class CollidingKey {
        private final String id;
        private final int fixedHash;

        private CollidingKey(String id) {
            this(id, 42);
        }

        private CollidingKey(String id, int fixedHash) {
            this.id = id;
            this.fixedHash = fixedHash;
        }

        @Override
        public int hashCode() {
            return fixedHash;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof CollidingKey other)) {
                return false;
            }
            return Objects.equals(id, other.id);
        }
    }

    @Test
    void putGetUpdateAndRemoveBasicOperationsWork() {
        CustomHashMap<String, Integer> map = new CustomHashMap<>();

        assertThat(map.isEmpty()).isTrue();
        assertThat(map.put("biryani", 299)).isNull();
        assertThat(map.put("biryani", 320)).isEqualTo(299);
        assertThat(map.get("biryani")).isEqualTo(320);
        assertThat(map.containsKey("biryani")).isTrue();
        assertThat(map.getOrDefault("dosa", 120)).isEqualTo(120);
        assertThat(map.size()).isEqualTo(1);

        assertThat(map.remove("biryani")).isEqualTo(320);
        assertThat(map.remove("biryani")).isNull();
        assertThat(map.containsKey("biryani")).isFalse();
        assertThat(map.isEmpty()).isTrue();
    }

    @Test
    void handlesHashCollisionsAcrossChainHeadMiddleTailAndMissingRemovals() {
        CustomHashMap<CollidingKey, String> map = new CustomHashMap<>(8);

        CollidingKey k1 = new CollidingKey("first");
        CollidingKey k2 = new CollidingKey("second");
        CollidingKey k3 = new CollidingKey("third");
        CollidingKey k4 = new CollidingKey("fourth");
        CollidingKey absentSameHash = new CollidingKey("absent");

        map.put(k1, "v1");
        map.put(k2, "v2");
        map.put(k3, "v3");
        map.put(k4, "v4");

        // Overwrite a middle colliding key without creating a duplicate node
        assertThat(map.put(k2, "v2-updated")).isEqualTo("v2");
        assertThat(map.size()).isEqualTo(4);
        assertThat(map.collisionCount()).isEqualTo(3);

        // Removing an absent key with matching hash does not corrupt the chain
        assertThat(map.remove(absentSameHash)).isNull();
        assertThat(map.size()).isEqualTo(4);

        // Remove middle, head, and tail entries cleanly without breaking chain
        assertThat(map.remove(k2)).isEqualTo("v2-updated");
        assertThat(map.remove(k1)).isEqualTo("v1");
        assertThat(map.remove(k4)).isEqualTo("v4");

        assertThat(map.size()).isEqualTo(1);
        assertThat(map.get(k3)).isEqualTo("v3");
        assertThat(map.get(k1)).isNull();
        assertThat(map.get(k2)).isNull();
        assertThat(map.get(k4)).isNull();
    }

    @Test
    void nullKeyCoexistsWithZeroHashCollidingKeysInBucketZero() {
        CustomHashMap<Object, String> map = new CustomHashMap<>(8);
        CollidingKey zeroHashKey1 = new CollidingKey("z1", 0);
        CollidingKey zeroHashKey2 = new CollidingKey("z2", 0);

        map.put(null, "null-val");
        map.put(zeroHashKey1, "z1-val");
        map.put(zeroHashKey2, "z2-val");

        assertThat(map.size()).isEqualTo(3);
        assertThat(map.containsKey(null)).isTrue();
        assertThat(map.get(null)).isEqualTo("null-val");
        assertThat(map.get(zeroHashKey1)).isEqualTo("z1-val");
        assertThat(map.get(zeroHashKey2)).isEqualTo("z2-val");

        assertThat(map.remove(zeroHashKey1)).isEqualTo("z1-val");
        assertThat(map.get(null)).isEqualTo("null-val");
        assertThat(map.remove(null)).isEqualTo("null-val");
        assertThat(map.containsKey(null)).isFalse();
        assertThat(map.get(zeroHashKey2)).isEqualTo("z2-val");
    }

    @Test
    void resizesAutomaticallyAndPreservesAllEntriesIncludingSmallLoadFactor() {
        CustomHashMap<Integer, String> map = new CustomHashMap<>(1, 0.25f);
        assertThat(map.capacity()).isEqualTo(1);
        assertThat(map.threshold()).isEqualTo(1);

        for (int i = 0; i < 100; i++) {
            map.put(i, "val-" + i);
            assertThat(map.size()).isLessThanOrEqualTo(map.threshold());
        }

        assertThat(map.size()).isEqualTo(100);
        assertThat(map.capacity()).isGreaterThanOrEqualTo(512);
        for (int i = 0; i < 100; i++) {
            assertThat(map.get(i)).isEqualTo("val-" + i);
        }

        map.clear();
        assertThat(map.isEmpty()).isTrue();
        assertThat(map.size()).isZero();
    }

    @Test
    void rejectsExtremeInvalidConstructorArgumentsAndClampsHugeFiniteLoadFactorThreshold() {
        assertThatThrownBy(() -> new CustomHashMap<String, String>(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomHashMap<String, String>(-5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomHashMap<String, String>(Integer.MIN_VALUE))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new CustomHashMap<String, String>(16, 0.0f))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomHashMap<String, String>(16, -0.75f))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomHashMap<String, String>(16, Float.NaN))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomHashMap<String, String>(16, Float.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomHashMap<String, String>(16, Float.NEGATIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class);

        CustomHashMap<String, String> hugeLoadFactorMap = new CustomHashMap<>(16, Float.MAX_VALUE);
        assertThat(hugeLoadFactorMap.capacity()).isEqualTo(16);
        assertThat(hugeLoadFactorMap.threshold()).isEqualTo(Integer.MAX_VALUE);
        hugeLoadFactorMap.put("a", "b");
        assertThat(hugeLoadFactorMap.get("a")).isEqualTo("b");
    }
}
