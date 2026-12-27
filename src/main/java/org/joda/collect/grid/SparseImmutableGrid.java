/*
 *  Copyright 2014-present Stephen Colebourne
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package org.joda.collect.grid;

import com.google.common.collect.ImmutableCollection;
import com.google.common.collect.ImmutableSet;
import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamField;
import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Immutable implementation of the {@code Grid} data structure.
 *
 * @param <V> the type of the value
 * @author Stephen Colebourne
 */
final class SparseImmutableGrid<V> extends ImmutableGrid<V> implements Serializable {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;
    /** Serialized fields, where unshared prevents the stream retaining a reference to the mutable content. */
    @Serial
    private static final ObjectStreamField[] serialPersistentFields = {
            new ObjectStreamField("rowCount", int.class),
            new ObjectStreamField("columnCount", int.class),
            new ObjectStreamField("keys", long[].class, true),
            new ObjectStreamField("cells", Cell[].class, true)
    };

    /**
     * The row count.
     */
    private final int rowCount;
    /**
     * The column count.
     */
    private final int columnCount;
    /**
     * The keys.
     */
    private final long[] keys;
    /**
     * The cells.
     */
    private final Cell<V>[] cells;
    /**
     * The cell set.
     */
    private transient @Nullable ImmutableSet<Cell<V>> cellSet;
    /**
     * The values.
     */
    private transient @Nullable ImmutableCollection<V> valueCollection;

    //-----------------------------------------------------------------------
    /**
     * Restricted constructor.
     */
    SparseImmutableGrid(Grid<V> gridToCopy) {
        this(gridToCopy.rowCount(), gridToCopy.columnCount(), gridToCopy.cells());
    }

    private long key(int row, int column) {
        return (((long) row) << 32) + column;
    }

    /**
     * Restricted constructor.
     */
    @SuppressWarnings("unchecked")
    SparseImmutableGrid(int rowCount, int columnCount, Iterable<? extends Cell<V>> cells) {
        validateCounts(rowCount, columnCount);
        this.rowCount = rowCount;
        this.columnCount = columnCount;

        List<Cell<V>> list = new ArrayList<>();
        for (Cell<V> cell : cells) {
            list.add(ImmutableCell.copyOf(cell).validateCounts(rowCount, columnCount));
        }
        list.sort(AbstractCell.comparator());
        int size = list.size();
        this.keys = new long[size];
        this.cells = new Cell[size];
        int i = 0;
        for (Cell<V> cell : list) {
            long key = key(cell.getRow(), cell.getColumn());
            if (i > 0 && this.keys[i - 1] == key) {
                throw new IllegalArgumentException("Duplicate row-column: " + cell.getRow() + "," + cell.getColumn());
            }
            this.keys[i] = key;
            this.cells[i] = cell;
            i++;
        }
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        if (rowCount < 0 || columnCount < 0 || keys == null || cells == null ||
                cells.getClass() != Cell[].class || keys.length != cells.length) {
            throw new InvalidObjectException("Invalid sparse grid dimensions or arrays");
        }
        // reference checks need no cell state, so reject before anything can use the grid
        for (Cell<V> cell : cells) {
            if (!(cell instanceof ImmutableCell<V>)) {
                throw new InvalidObjectException("Invalid sparse grid cell");
            }
        }
        // legacy streams may be unsorted, and lookups need sorted keys even before validation runs
        // only the keys are read here, as cell state may not be restored yet in a cyclic graph
        Integer[] order = new Integer[keys.length];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        Arrays.sort(order, (a, b) -> Long.compare(keys[a], keys[b]));
        long[] sortedKeys = new long[keys.length];
        Cell<V>[] sortedCells = Arrays.copyOf(cells, cells.length);
        for (int i = 0; i < order.length; i++) {
            sortedKeys[i] = keys[order[i]];
            sortedCells[i] = cells[order[i]];
        }
        System.arraycopy(sortedKeys, 0, keys, 0, keys.length);
        System.arraycopy(sortedCells, 0, cells, 0, cells.length);
        // in a cyclic graph the cell state may not be fully read yet
        input.registerValidation(this::validateStreamCells, 0);
    }

    private void validateStreamCells() throws InvalidObjectException {
        for (int i = 0; i < cells.length; i++) {
            Cell<V> cell = cells[i];
            if (!exists(cell.getRow(), cell.getColumn()) || cell.getValue() == null) {
                throw new InvalidObjectException("Invalid sparse grid cell");
            }
            // the order may be unsorted in older streams, but each key must match its cell
            if (keys[i] != key(cell.getRow(), cell.getColumn())) {
                throw new InvalidObjectException("Invalid sparse grid key");
            }
        }
        try {
            SparseImmutableGrid<V> sorted = new SparseImmutableGrid<>(rowCount, columnCount, Arrays.asList(cells));
            System.arraycopy(sorted.keys, 0, keys, 0, keys.length);
            System.arraycopy(sorted.cells, 0, cells, 0, cells.length);
            // hashing during deserialization may have cached the original cells
            cellSet = null;
            valueCollection = null;
        } catch (IllegalArgumentException ex) {
            InvalidObjectException invalid = new InvalidObjectException("Invalid sparse grid cells");
            invalid.initCause(ex);
            throw invalid;
        }
    }

    //-----------------------------------------------------------------------
    @Override
    public int rowCount() {
        return rowCount;
    }

    @Override
    public int columnCount() {
        return columnCount;
    }

    //-----------------------------------------------------------------------
    @Override
    public int size() {
        return cells.length;
    }

    @Override
    public boolean contains(int row, int column) {
        if (exists(row, column)) {
            return Arrays.binarySearch(keys, key(row, column)) >= 0;
        }
        return false;
    }

    @Override
    public @Nullable V get(int row, int column) {
        if (exists(row, column)) {
            int index = Arrays.binarySearch(keys, key(row, column));
            if (index >= 0) {
                return cells[index].getValue();
            }
        }
        return null;
    }

    @Override
    public @Nullable Cell<V> cell(int row, int column) {
        if (exists(row, column)) {
            int index = Arrays.binarySearch(keys, key(row, column));
            if (index >= 0) {
                return cells[index];
            }
        }
        return null;
    }

    //-----------------------------------------------------------------------
    @Override
    public ImmutableSet<Cell<V>> cells() {
        ImmutableSet<Cell<V>> c = cellSet;
        if (c == null) {
            c = ImmutableSet.copyOf(cells);
            cellSet = c;
        }
        return c;
    }

    @Override
    public ImmutableCollection<V> values() {
        ImmutableCollection<V> v = valueCollection;
        if (v == null) {
            v = super.values();
            valueCollection = v;
        }
        return v;
    }

}
