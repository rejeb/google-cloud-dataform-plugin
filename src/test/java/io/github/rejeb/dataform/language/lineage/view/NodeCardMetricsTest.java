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
import io.github.rejeb.dataform.language.lineage.layout.NodePosition;
import io.github.rejeb.dataform.language.lineage.model.CardColumns;
import org.junit.jupiter.api.Test;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NodeCardMetricsTest {

    private static final NodePosition POS = new NodePosition("n", 100, 40, 0, 170);

    private static CardColumns columns(int rows) {
        List<ColumnRef> list = new ArrayList<>();
        for (int i = 0; i < rows; i++) list.add(new ColumnRef("p.d.t", "c" + i));
        return new CardColumns(list);
    }

    @Test
    void aCardWithoutRowsAddsNoHeight() {
        assertEquals(0, NodeCardMetrics.rowsHeight(columns(0), false));
    }

    @Test
    void eachRowIsTwentyFourPixelsHigh() {
        assertEquals(3 * 24, NodeCardMetrics.rowsHeight(columns(3), false));
    }

    @Test
    void aScrollingCardIsTwelveRowsAndTwoArrowStripsHigh() {
        assertEquals(14, NodeCardMetrics.ARROW_STRIP_H);
        assertEquals(12 * 24 + 2 * 14, NodeCardMetrics.rowsHeight(columns(15), false));
        assertEquals(12 * 24, NodeCardMetrics.rowsHeight(columns(12), false));
    }

    @Test
    void aNoteAddsTwentyTwoPixels() {
        assertEquals(2 * 24 + 22, NodeCardMetrics.rowsHeight(columns(2), true));
        assertEquals(22, NodeCardMetrics.rowsHeight(columns(0), true));
    }

    @Test
    void rowsAreStackedUnderTheHeader() {
        assertEquals(new Rectangle(100, 40 + 52 + 2 * 24, 170, 24), NodeCardMetrics.rowBounds(POS, 52, columns(3), 2, 0));
    }

    @Test
    void rowsOfAScrollingCardStartUnderTheTopStripAndMoveWithTheOffset() {
        assertEquals(new Rectangle(100, 40 + 52 + 14, 170, 12 * 24), NodeCardMetrics.listBounds(POS, 52, columns(15)));
        assertEquals(new Rectangle(100, 40 + 52 + 14 + 2 * 24, 170, 24), NodeCardMetrics.rowBounds(POS, 52, columns(15), 2, 0));
        assertEquals(new Rectangle(100, 40 + 52 + 14 + 2 * 24 - 30, 170, 24), NodeCardMetrics.rowBounds(POS, 52, columns(15), 2, 30));
    }

    @Test
    void theArrowStripsFrameTheWindow() {
        assertEquals(new Rectangle(100, 40 + 52, 170, 14), NodeCardMetrics.arrowBounds(POS, 52, columns(15), true));
        assertEquals(new Rectangle(100, 40 + 52 + 14 + 12 * 24, 170, 14), NodeCardMetrics.arrowBounds(POS, 52, columns(15), false));
    }

    @Test
    void theNoteSitsUnderTheRowsAndUnderTheBottomStrip() {
        assertEquals(new Rectangle(100, 40 + 52 + 2 * 24, 170, 22), NodeCardMetrics.noteBounds(POS, 52, columns(2)));
        assertEquals(new Rectangle(100, 40 + 52 + 12 * 24 + 2 * 14, 170, 22), NodeCardMetrics.noteBounds(POS, 52, columns(15)));
    }

    @Test
    void maxScrollIsTheHeightOfTheRowsPastTwelve() {
        assertEquals(3 * 24, NodeCardMetrics.maxScroll(columns(15)));
        assertEquals(0, NodeCardMetrics.maxScroll(columns(12)));
    }
}
