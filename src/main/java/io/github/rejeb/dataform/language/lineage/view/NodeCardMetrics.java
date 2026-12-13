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

import io.github.rejeb.dataform.language.columns.model.ColumnRef;
import io.github.rejeb.dataform.language.lineage.dataplex.DataplexLineageClient;
import io.github.rejeb.dataform.language.lineage.layout.NodePosition;
import io.github.rejeb.dataform.language.lineage.model.CardColumns;
import org.jetbrains.annotations.NotNull;

import java.awt.Rectangle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Geometry of the part of a node card that sits under its header: the column rows, the arrow
 * strips framing the rows of a card that scrolls, and the note row, and of what is laid over a
 * card with the recorded lineage: the freshness icon and the expanders.
 */
final class NodeCardMetrics {

    static final int ROW_H = 24;
    static final int NOTE_H = 22;
    static final int TOGGLE_BAND_H = 18;
    static final int ARROW_STRIP_H = 14;
    static final int INFO_SIZE = 12;
    static final int INFO_GAP = 2;
    private static final int INFO_RIGHT = 5;
    private static final int INFO_TOP = 4;
    private static final int EXPANDER_H = 18;
    private static final int EXPANDER_MIN_W = 26;
    private static final int EXPANDER_PAD = 12;
    private static final int EXPANDER_CHAR_W = 7;
    private static final int EXPANDER_OUT_X = 12;
    private static final int EXPANDER_OUT_Y = 9;

    private NodeCardMetrics() {
    }

    /**
     * @param columns the rows of the card
     * @param note    whether the card carries a note row
     * @return the height the card needs under its header
     */
    static int rowsHeight(@NotNull CardColumns columns, boolean note) {
        return columns.shownRows() * ROW_H + stripsHeight(columns) + (note ? NOTE_H : 0);
    }

    /**
     * @return the world bounds of the window the rows of the card are shown in, under the top strip
     */
    static @NotNull Rectangle listBounds(@NotNull NodePosition pos, int nodeH, @NotNull CardColumns columns) {
        return new Rectangle(left(pos), windowTop(pos, nodeH, columns), pos.width(), columns.shownRows() * ROW_H);
    }

    /**
     * @param up whether the strip above the rows, else the one under them
     * @return the world bounds of an arrow strip of a card that scrolls
     */
    static @NotNull Rectangle arrowBounds(@NotNull NodePosition pos, int nodeH, @NotNull CardColumns columns, boolean up) {
        int y = up ? top(pos) + nodeH : windowTop(pos, nodeH, columns) + columns.shownRows() * ROW_H;
        return new Rectangle(left(pos), y, pos.width(), ARROW_STRIP_H);
    }

    /**
     * @param rowIndex the index of the row in the card
     * @param offset   how far the rows of the card are scrolled, in world pixels
     * @return the world bounds of that column row, whether or not the window shows it
     */
    static @NotNull Rectangle rowBounds(@NotNull NodePosition pos, int nodeH, @NotNull CardColumns columns,
                                        int rowIndex, int offset) {
        return new Rectangle(left(pos), windowTop(pos, nodeH, columns) + rowIndex * ROW_H - offset, pos.width(), ROW_H);
    }

    /**
     * @return how far the rows of the card can be scrolled, {@code 0} when it does not scroll
     */
    static int maxScroll(@NotNull CardColumns columns) {
        return (columns.rows().size() - columns.shownRows()) * ROW_H;
    }

    /**
     * @param positions the positions of the nodes
     * @param nodeH     the height of a node header
     * @param columns   the rows of the card of a node
     * @param offset    how far the rows of the card of a node are scrolled
     * @return the world bounds of every column row the window of its card shows, clipped to that
     * window, by column id
     */
    static @NotNull Map<String, Rectangle> rowBounds(@NotNull Map<String, NodePosition> positions, int nodeH,
                                                     @NotNull Function<String, CardColumns> columns,
                                                     @NotNull ToIntFunction<String> offset) {
        Map<String, Rectangle> bounds = new LinkedHashMap<>();
        for (NodePosition pos : positions.values()) {
            CardColumns card = columns.apply(pos.id());
            List<ColumnRef> rows = card.rows();
            if (rows.isEmpty()) continue;
            Rectangle window = listBounds(pos, nodeH, card);
            int scrolled = offset.applyAsInt(pos.id());
            for (int i = 0; i < rows.size(); i++) {
                Rectangle shown = rowBounds(pos, nodeH, card, i, scrolled).intersection(window);
                if (!shown.isEmpty()) bounds.put(rows.get(i).id(), shown);
            }
        }
        return bounds;
    }

    /**
     * @return the world bounds of the note row, under the rows and the bottom strip
     */
    static @NotNull Rectangle noteBounds(@NotNull NodePosition pos, int nodeH, @NotNull CardColumns columns) {
        int y = top(pos) + nodeH + columns.shownRows() * ROW_H + stripsHeight(columns);
        return new Rectangle(left(pos), y, pos.width(), NOTE_H);
    }

    /**
     * @return the world bounds of the freshness icon, in the top-right corner of the header
     */
    static @NotNull Rectangle infoBounds(@NotNull NodePosition pos) {
        return new Rectangle(left(pos) + pos.width() - INFO_RIGHT - INFO_SIZE, top(pos) + INFO_TOP, INFO_SIZE, INFO_SIZE);
    }

    /**
     * @param hidden the number of entities known but not loaded, negative when it is unknown
     * @return the text of the expander: "+N", or "+" when the number is unknown
     */
    static @NotNull String expanderLabel(int hidden) {
        return hidden < 0 ? "+" : "+" + hidden;
    }

    /**
     * @param cardHeight the height of the whole card, header and rows
     * @param direction  the side the expander loads
     * @param label      the text of the expander
     * @return the world bounds of the expander pill: across the top-left corner of the card for
     * upstream, across its bottom-right corner for downstream
     */
    static @NotNull Rectangle expanderBounds(@NotNull NodePosition pos, int cardHeight,
                                             @NotNull DataplexLineageClient.Direction direction, @NotNull String label) {
        int width = Math.max(EXPANDER_MIN_W, EXPANDER_PAD + EXPANDER_CHAR_W * label.length());
        if (direction == DataplexLineageClient.Direction.UPSTREAM) {
            return new Rectangle(left(pos) - EXPANDER_OUT_X, top(pos) - EXPANDER_OUT_Y, width, EXPANDER_H);
        }
        return new Rectangle(left(pos) + pos.width() + EXPANDER_OUT_X - width,
                top(pos) + cardHeight + EXPANDER_OUT_Y - EXPANDER_H, width, EXPANDER_H);
    }

    private static int stripsHeight(@NotNull CardColumns columns) {
        return columns.scrolls() ? 2 * ARROW_STRIP_H : 0;
    }

    private static int windowTop(@NotNull NodePosition pos, int nodeH, @NotNull CardColumns columns) {
        return top(pos) + nodeH + (columns.scrolls() ? ARROW_STRIP_H : 0);
    }

    private static int left(@NotNull NodePosition pos) {
        return (int) Math.round(pos.x());
    }

    private static int top(@NotNull NodePosition pos) {
        return (int) Math.round(pos.y());
    }
}
