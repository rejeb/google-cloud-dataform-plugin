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

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.LongSupplier;

/**
 * Decides, for each wheel event, whether a node card scrolls its rows or the canvas moves. Wheel
 * events closer together than {@link #GESTURE_GAP_MS} form one gesture, and a gesture stays with
 * what took its first event: a card that reaches its end keeps the gesture, and a pan that slides
 * a card under the pointer keeps panning.
 */
final class CardWheelRouter {

    static final long GESTURE_GAP_MS = 300;

    private final LongSupplier clockMillis;
    private long lastEventAt = Long.MIN_VALUE;
    private boolean canvasOwns;
    private @Nullable String ownerCard;

    CardWheelRouter(@NotNull LongSupplier clockMillis) {
        this.clockMillis = clockMillis;
    }

    /**
     * @param cardUnderPointer the card under the pointer whose rows scroll, {@code null} if none
     * @param roomThatWay      whether that card can still scroll in the direction of the wheel
     * @return the card the wheel event scrolls, {@code null} when the canvas takes it
     */
    @Nullable String route(@Nullable String cardUnderPointer, boolean roomThatWay) {
        if (sameGesture()) {
            if (canvasOwns) return null;
            if (ownerCard != null) return ownerCard;
        }
        if (cardUnderPointer != null && roomThatWay) {
            canvasOwns = false;
            ownerCard = cardUnderPointer;
            return cardUnderPointer;
        }
        toCanvas();
        return null;
    }

    /**
     * Gives the current gesture to the canvas, for a wheel event that zooms or pans sideways.
     */
    void giveToCanvas() {
        sameGesture();
        toCanvas();
    }

    private boolean sameGesture() {
        long now = clockMillis.getAsLong();
        boolean same = lastEventAt != Long.MIN_VALUE && now - lastEventAt < GESTURE_GAP_MS;
        lastEventAt = now;
        return same;
    }

    private void toCanvas() {
        canvasOwns = true;
        ownerCard = null;
    }
}
