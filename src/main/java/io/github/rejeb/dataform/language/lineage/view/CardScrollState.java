/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.rejeb.dataform.language.lineage.view;

import io.github.rejeb.dataform.language.lineage.model.CardColumns;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * How far the rows of each node card are scrolled, in world pixels. A card that does not scroll
 * is at the top.
 */
final class CardScrollState {

    private static final int WINDOW_H = CardColumns.MAX_ROWS * NodeCardMetrics.ROW_H;

    private final Map<String, Double> offsets = new HashMap<>();

    /**
     * @return how far the rows of the card are scrolled
     */
    int offset(@NotNull String nodeId) {
        return (int) Math.round(offsets.getOrDefault(nodeId, 0.0));
    }

    /**
     * Scrolls the rows of a card, no further than its top and its end.
     *
     * @param worldDelta the distance to scroll, positive towards the end of the list
     * @param max        how far the rows of the card can be scrolled
     * @return whether the shown rows moved
     */
    boolean scrollBy(@NotNull String nodeId, double worldDelta, int max) {
        int before = offset(nodeId);
        double current = offsets.getOrDefault(nodeId, 0.0);
        offsets.put(nodeId, Math.clamp(current + worldDelta, 0.0, (double) max));
        return offset(nodeId) != before;
    }

    /**
     * Scrolls a row into the middle of the window of its card, unless the window already shows
     * the whole row.
     *
     * @param rowIndex the index of the row in the card
     * @param max      how far the rows of the card can be scrolled
     */
    void reveal(@NotNull String nodeId, int rowIndex, int max) {
        int top = rowIndex * NodeCardMetrics.ROW_H;
        int current = offset(nodeId);
        if (top >= current && top + NodeCardMetrics.ROW_H <= current + WINDOW_H) return;
        int centred = top - (WINDOW_H - NodeCardMetrics.ROW_H) / 2;
        offsets.put(nodeId, (double) Math.clamp(centred, 0, max));
    }

    /**
     * Keeps the offsets of the cards that still scroll, clamped to their new end, and forgets the
     * others.
     *
     * @param maxById how far the rows of each card that scrolls can be scrolled
     */
    void retain(@NotNull Map<String, Integer> maxById) {
        offsets.entrySet().removeIf(entry -> maxById.getOrDefault(entry.getKey(), 0) <= 0);
        offsets.replaceAll((id, offset) -> Math.min(offset, maxById.get(id)));
    }
}
