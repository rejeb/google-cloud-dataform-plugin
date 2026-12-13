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

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CardWheelRouterTest {

    private final AtomicLong now = new AtomicLong(10_000);
    private final CardWheelRouter router = new CardWheelRouter(now::get);

    private void pause() {
        now.addAndGet(CardWheelRouter.GESTURE_GAP_MS + 1);
    }

    private void step() {
        now.addAndGet(16);
    }

    @Test
    void theGestureGapIsThreeHundredMilliseconds() {
        assertEquals(300, CardWheelRouter.GESTURE_GAP_MS);
    }

    @Test
    void noCardMeansTheCanvas() {
        assertNull(router.route(null, false));
    }

    @Test
    void aCardWithRoomTakesTheWheel() {
        assertEquals("n", router.route("n", true));
    }

    @Test
    void aCardAtItsEndHandsAFreshGestureToTheCanvas() {
        assertNull(router.route("n", false));
    }

    @Test
    void aCardKeepsItsGestureAtItsEnd() {
        router.route("n", true);
        step();
        assertEquals("n", router.route("n", false));
    }

    @Test
    void aCardKeepsItsGestureWhenThePointerLeavesIt() {
        router.route("n", true);
        step();
        assertEquals("n", router.route(null, false));
    }

    @Test
    void aCanvasGestureKeepsPanningOverACard() {
        router.route(null, false);
        step();
        assertNull(router.route("n", true));
    }

    @Test
    void aPauseStartsANewGesture() {
        router.route("n", true);
        step();
        router.route("n", false);
        pause();
        assertNull(router.route("n", false));
        pause();
        assertEquals("n", router.route("n", true));
    }
}
