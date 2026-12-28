package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.repository.OrderQueryRepository.OrderNumberSummary;
import com.fooddelivery.repository.OrderRepository;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderNumberTrieIndexTest {

    @Test
    void warmsUpFromProjectedSummaryQueryOnceAndSupportsPrefixSearchAndRemoval() {
        OrderRepository repo = mock(OrderRepository.class);
        when(repo.findOrderNumberSummariesForTrie(50_000))
                .thenReturn(List.of(new OrderNumberSummary("ord-1", "CR-20261220-ALPHA1")));

        OrderNumberTrieIndex index = new OrderNumberTrieIndex();
        List<String> firstSearch = index.searchOrderIdsByPrefix("CR-20261220-ALP", 10, repo);
        List<String> secondSearch = index.searchOrderIdsByPrefix("cr-20261220", 10, repo);

        assertThat(firstSearch).containsExactly("ord-1");
        assertThat(secondSearch).containsExactly("ord-1");
        verify(repo, times(1)).findOrderNumberSummariesForTrie(50_000);

        index.indexOrder("CR-20261220-BETA22", "ord-2");
        assertThat(index.indexedCount()).isEqualTo(2);
        assertThat(index.searchOrderIdsByPrefix("CR-20261220-BET", 10, repo)).containsExactly("ord-2");

        index.removeOrder("ord-1");
        assertThat(index.searchOrderIdsByPrefix("CR-20261220-ALP", 10, repo)).isEmpty();
        assertThat(index.indexedCount()).isEqualTo(1);
    }
}
