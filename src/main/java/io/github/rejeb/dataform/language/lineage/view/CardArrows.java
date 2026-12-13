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
import io.github.rejeb.dataform.language.lineage.model.CardColumns;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;
import java.util.List;
import java.util.function.Function;

/**
 * The arrows of a node card that scrolls: the up arrow while rows are hidden above the window, the
 * down arrow while rows are hidden under it. An arrow takes the colour of the nearest hidden marked
 * row on its side.
 *
 * @param up         whether rows are hidden above the window
 * @param down       whether rows are hidden under the window
 * @param upColour   the colour of the nearest marked row hidden above, {@code null} if none
 * @param downColour the colour of the nearest marked row hidden under, {@code null} if none
 */
record CardArrows(boolean up, boolean down, @Nullable Color upColour, @Nullable Color downColour) {

    private static final CardArrows NONE = new CardArrows(false, false, null, null);

    /**
     * @param rows       the rows of the card, in table order
     * @param offset     how far the rows are scrolled, in world pixels
     * @param markColour the colour of a marked row by column id, {@code null} for a row that is not marked
     * @return the arrows the card shows
     */
    static @NotNull CardArrows of(@NotNull List<ColumnRef> rows, int offset,
                                  @NotNull Function<String, @Nullable Color> markColour) {
        CardColumns card = new CardColumns(rows);
        if (!card.scrolls()) return NONE;
        int windowBottom = offset + card.shownRows() * NodeCardMetrics.ROW_H;
        Color above = null;
        Color below = null;
        for (int i = 0; i < rows.size(); i++) {
            int top = i * NodeCardMetrics.ROW_H;
            if (top + NodeCardMetrics.ROW_H <= offset) {
                Color colour = markColour.apply(rows.get(i).id());
                if (colour != null) above = colour;
            } else if (top >= windowBottom && below == null) {
                below = markColour.apply(rows.get(i).id());
            }
        }
        return new CardArrows(offset > 0, offset < NodeCardMetrics.maxScroll(card), above, below);
    }
}
