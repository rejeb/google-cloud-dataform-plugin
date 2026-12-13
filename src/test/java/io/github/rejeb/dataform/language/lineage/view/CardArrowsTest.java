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
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CardArrowsTest {

    private static List<ColumnRef> rows(int count) {
        List<ColumnRef> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) rows.add(new ColumnRef("p.d.t", "c" + i));
        return rows;
    }

    private static String id(int index) {
        return new ColumnRef("p.d.t", "c" + index).id();
    }

    @Test
    void aShortListHasNoArrow() {
        CardArrows arrows = CardArrows.of(rows(12), 0, id -> Color.RED);
        assertFalse(arrows.up());
        assertFalse(arrows.down());
    }

    @Test
    void aListAtTheTopHasOnlyTheDownArrow() {
        CardArrows arrows = CardArrows.of(rows(20), 0, id -> null);
        assertFalse(arrows.up());
        assertTrue(arrows.down());
        assertNull(arrows.downColour());
    }

    @Test
    void aListAtTheEndHasOnlyTheUpArrow() {
        CardArrows arrows = CardArrows.of(rows(20), 8 * 24, id -> null);
        assertTrue(arrows.up());
        assertFalse(arrows.down());
    }

    @Test
    void theNearestHiddenMarkedRowColoursEachArrow() {
        Map<String, Color> marks = Map.of(id(0), Color.RED, id(2), Color.GREEN, id(3), Color.ORANGE,
                id(17), Color.BLUE, id(19), Color.MAGENTA);
        CardArrows arrows = CardArrows.of(rows(20), 3 * 24, marks::get);
        assertEquals(Color.GREEN, arrows.upColour());
        assertEquals(Color.BLUE, arrows.downColour());
    }

    @Test
    void aPartlyHiddenRowDoesNotColourTheArrow() {
        CardArrows arrows = CardArrows.of(rows(20), 10, Map.of(id(0), Color.RED)::get);
        assertTrue(arrows.up());
        assertNull(arrows.upColour());
    }
}
