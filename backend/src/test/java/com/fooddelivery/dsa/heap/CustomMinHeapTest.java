package com.fooddelivery.dsa.heap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class CustomMinHeapTest {

    @Test
    void insertsPeeksExtractsResizesAndHeapifiesInDeterministicMinOrder() {
        CustomMinHeap<Integer> heap = new CustomMinHeap<>(2, Comparator.naturalOrder());
        assertThat(heap.isEmpty()).isTrue();

        for (int i = 20; i >= 1; i--) {
            heap.insert(i);
        }

        assertThat(heap.size()).isEqualTo(20);
        assertThat(heap.peek()).isEqualTo(1);

        List<Integer> extracted = new ArrayList<>();
        while (!heap.isEmpty()) {
            extracted.add(heap.extractMin());
        }
        assertThat(extracted).containsExactly(
                1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20
        );

        assertThatThrownBy(heap::peek).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(heap::extractMin).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> heap.insert(null)).isInstanceOf(IllegalArgumentException.class);

        CustomMinHeap<String> batchHeap = CustomMinHeap.heapify(
                List.of("partner-c", "partner-a", "partner-b"), String::compareTo
        );
        assertThat(batchHeap.extractMin()).isEqualTo("partner-a");
        assertThat(batchHeap.extractMin()).isEqualTo("partner-b");
        assertThat(batchHeap.extractMin()).isEqualTo("partner-c");
    }
}
