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
package io.github.rejeb.dataform.language.lineage.model;

import io.github.rejeb.dataform.language.columns.model.ColumnRef;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The column rows a node card lists, in table order. Past {@link #MAX_ROWS} the card shows a
 * window of that many rows and scrolls the rest.
 *
 * @param rows the columns listed in the card, in table order
 */
public record CardColumns(@NotNull List<ColumnRef> rows) {

    /** A card never shows more rows than this at once. */
    public static final int MAX_ROWS = 12;

    /** A card without any row. */
    public static final CardColumns NONE = new CardColumns(List.of());

    public CardColumns {
        rows = List.copyOf(rows);
    }

    /**
     * @return whether the card lists more rows than it shows at once
     */
    public boolean scrolls() {
        return rows.size() > MAX_ROWS;
    }

    /**
     * @return the number of rows the card shows at once
     */
    public int shownRows() {
        return Math.min(rows.size(), MAX_ROWS);
    }
}
