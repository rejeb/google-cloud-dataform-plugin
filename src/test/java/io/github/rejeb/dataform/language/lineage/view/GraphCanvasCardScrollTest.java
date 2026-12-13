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

import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import io.github.rejeb.dataform.language.columns.analysis.ColumnLineageGraph;
import io.github.rejeb.dataform.language.columns.analysis.Confidence;
import io.github.rejeb.dataform.language.columns.model.ColumnRef;
import io.github.rejeb.dataform.language.lineage.graph.LineageGraph;
import io.github.rejeb.dataform.language.lineage.graph.LineageNode;
import io.github.rejeb.dataform.language.lineage.model.LineageModel;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.List;

public class GraphCanvasCardScrollTest extends BasePlatformTestCase {

    private static final LineageNode WIDE = LineageViewFixtures.node("p.d.wide", "d", "table", List.of(), null);
    private static final LineageNode OUT = LineageViewFixtures.node("p.d.out", "d", "table", List.of(), null);
    private static final ColumnRef TOTAL = new ColumnRef("p.d.out", "total");

    private static ColumnRef wide(int index) {
        return new ColumnRef("p.d.wide", "c" + index);
    }

    private static LineageModel model() {
        LineageModel model = new LineageModel(null);
        model.setGraph(LineageGraph.builder().addNode(WIDE).addNode(OUT).addEdge(WIDE.id(), OUT.id()).build());
        ColumnLineageGraph.Builder columns = ColumnLineageGraph.builder();
        for (int i = 0; i < 20; i++) columns.addColumn(wide(i));
        columns.addColumn(TOTAL);
        columns.addEdge(wide(18).id(), TOTAL.id(), Confidence.DIRECT);
        model.setColumnGraph(columns.build());
        model.toggleExpanded(WIDE.id());
        return model;
    }

    private GraphCanvas canvas(LineageModel model) {
        GraphCanvas canvas = new GraphCanvas(getProject(), model);
        canvas.setBounds(0, 0, 900, 700);
        canvas.setMinimapShown(false);
        return canvas;
    }

    private static Rectangle extentOf(GraphCanvas canvas, LineageModel model, String id) {
        Rectangle extent = null;
        for (int y = 0; y < canvas.getHeight(); y++) {
            for (int x = 0; x < canvas.getWidth(); x += 2) {
                canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false));
                if (!id.equals(model.hoverId())) continue;
                if (extent == null) extent = new Rectangle(x, y, 0, 0);
                else extent.add(x, y);
            }
        }
        assertNotNull("No point over " + id, extent);
        return extent;
    }

    private static Point middleOf(Rectangle card) {
        return new Point(card.x + card.width / 2, card.y + card.height / 2);
    }

    private static String columnAt(GraphCanvas canvas, LineageModel model, Point point) {
        click(canvas, point);
        String column = model.selectedColumnId();
        click(canvas, point);
        return column;
    }

    private static void click(GraphCanvas canvas, Point point) {
        canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_CLICKED, 0, InputEvent.BUTTON1_DOWN_MASK,
                point.x, point.y, 1, false, MouseEvent.BUTTON1));
    }

    private static void turnWheel(GraphCanvas canvas, Point point, int modifiers, int rotation) {
        canvas.dispatchEvent(new MouseWheelEvent(canvas, MouseEvent.MOUSE_WHEEL, 0, modifiers,
                point.x, point.y, point.x, point.y, 0, false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, rotation, rotation));
    }

    public void testWheelOverAScrollingCardScrollsItsRowsNotTheGraph() {
        LineageModel model = model();
        GraphCanvas canvas = canvas(model);
        Point middle = middleOf(extentOf(canvas, model, WIDE.id()));
        String before = columnAt(canvas, model, middle);
        GraphCanvas.ViewportState viewport = canvas.viewportState();

        turnWheel(canvas, middle, 0, 1);

        assertEquals(viewport, canvas.viewportState());
        assertNotNull(before);
        assertFalse(before.equals(columnAt(canvas, model, middle)));
    }

    public void testWheelUpOverACardAtItsTopPansTheGraph() {
        LineageModel model = model();
        GraphCanvas canvas = canvas(model);
        Point middle = middleOf(extentOf(canvas, model, WIDE.id()));
        double before = canvas.viewportState().offsetY();

        turnWheel(canvas, middle, 0, -1);

        assertTrue(canvas.viewportState().offsetY() > before);
    }

    public void testShiftWheelOverACardPansTheGraphSideways() {
        LineageModel model = model();
        GraphCanvas canvas = canvas(model);
        Point middle = middleOf(extentOf(canvas, model, WIDE.id()));
        double before = canvas.viewportState().offsetX();

        turnWheel(canvas, middle, InputEvent.SHIFT_DOWN_MASK, 1);

        assertTrue(canvas.viewportState().offsetX() < before);
    }

    public void testSelectingAColumnScrollsAHiddenLineageRowIntoView() {
        LineageModel model = model();
        GraphCanvas canvas = canvas(model);
        Rectangle card = extentOf(canvas, model, WIDE.id());
        double zoom = canvas.viewportState().zoom();
        Point lastShownRow = new Point(card.x + card.width / 2,
                card.y + card.height - (int) Math.round((NodeCardMetrics.ARROW_STRIP_H + 12) * zoom));
        assertEquals(wide(11).id(), columnAt(canvas, model, lastShownRow));

        model.selectColumn(TOTAL.id());

        click(canvas, lastShownRow);
        assertEquals(wide(19).id(), model.selectedColumnId());
    }
}
