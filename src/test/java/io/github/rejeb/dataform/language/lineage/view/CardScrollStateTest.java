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

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CardScrollStateTest {

    private static final int MAX = 8 * 24;

    @Test
    void aCardStartsAtTheTop() {
        assertEquals(0, new CardScrollState().offset("n"));
    }

    @Test
    void scrollingIsClampedToTheList() {
        CardScrollState state = new CardScrollState();
        assertTrue(state.scrollBy("n", 500, MAX));
        assertEquals(MAX, state.offset("n"));
        assertTrue(state.scrollBy("n", -1000, MAX));
        assertEquals(0, state.offset("n"));
    }

    @Test
    void scrollingAtTheEndReportsNoChange() {
        CardScrollState state = new CardScrollState();
        assertFalse(state.scrollBy("n", -10, MAX));
        state.scrollBy("n", MAX, MAX);
        assertFalse(state.scrollBy("n", 10, MAX));
    }

    @Test
    void smallStepsAddUp() {
        CardScrollState state = new CardScrollState();
        for (int i = 0; i < 4; i++) state.scrollBy("n", 0.5, MAX);
        assertEquals(2, state.offset("n"));
    }

    @Test
    void revealLeavesAVisibleRowAlone() {
        CardScrollState state = new CardScrollState();
        state.reveal("n", 11, MAX);
        assertEquals(0, state.offset("n"));
    }

    @Test
    void revealCentresAHiddenRow() {
        CardScrollState state = new CardScrollState();
        state.reveal("n", 14, 20 * 24);
        assertEquals(14 * 24 - (12 * 24 - 24) / 2, state.offset("n"));
    }

    @Test
    void revealNeverScrollsPastTheEnd() {
        CardScrollState state = new CardScrollState();
        state.reveal("n", 19, MAX);
        assertEquals(MAX, state.offset("n"));
    }

    @Test
    void retainForgetsCardsThatNoLongerScrollAndClampsTheRest() {
        CardScrollState state = new CardScrollState();
        state.scrollBy("gone", 50, MAX);
        state.scrollBy("short", 50, MAX);
        state.scrollBy("kept", 150, MAX);
        state.retain(Map.of("short", 0, "kept", 100));
        assertEquals(0, state.offset("gone"));
        assertEquals(0, state.offset("short"));
        assertEquals(100, state.offset("kept"));
        state.retain(Map.of("gone", MAX));
        assertEquals(0, state.offset("gone"));
    }
}
