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

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableCollection;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableList.Builder;
import java.io.InvalidObjectException;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Abstract implementation of the {@code Grid} data structure.
 *
 * @param <V> the type of the value
 * @author Stephen Colebourne
 */
abstract class AbstractGrid<V> implements Grid<V> {

    /**
     * Validates the row and column counts.
     *
     * @param rowCount  the row count
     * @param columnCount  the column count
     */
    static void validateCounts(int rowCount, int columnCount) {
        if (rowCount < 0) {
            throw new IllegalArgumentException("Row count must not be negative: " + rowCount + " < 0");
        }
        if (columnCount < 0) {
            throw new IllegalArgumentException("Column count must not be negative: " + columnCount + " < 0");
        }
    }

    static int denseCapacity(int rowCount, int columnCount) {
        validateCounts(rowCount, columnCount);
        long capacity = (long) rowCount * columnCount;
        if (capacity > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Grid is too large for dense storage: " + rowCount + "x" + columnCount);
        }
        return (int) capacity;
    }

    static void validateStreamCounts(int rowCount, int columnCount) throws InvalidObjectException {
        if (rowCount < 0 || columnCount < 0) {
            throw new InvalidObjectException("Invalid grid dimensions");
        }
    }

    static void validateDenseStream(int rowCount, int columnCount, int size, @Nullable Object @Nullable [] values)
            throws InvalidObjectException {

        validateStreamCounts(rowCount, columnCount);
        if (values == null || values.getClass() != Object[].class || values.length != (long) rowCount * columnCount) {
            throw new InvalidObjectException("Invalid dense grid values");
        }
        int count = 0;
        for (Object value : values) {
            if (value != null) {
                count++;
            }
        }
        if (count != size) {
            throw new InvalidObjectException("Invalid dense grid size");
        }
    }

    //-----------------------------------------------------------------------
    /**
     * Restricted constructor.
     */
    AbstractGrid() {
    }

    //-----------------------------------------------------------------------
    @Override
    public boolean exists(int row, int column) {
        return row >= 0 && row < rowCount() && column >= 0 && column < columnCount();
    }

    //-----------------------------------------------------------------------
    @Override
    public boolean isFull() {
        return size() == (long) rowCount() * columnCount();
    }

    @Override
    public boolean isEmpty() {
        return size() == 0;
    }

    @Override
    public int size() {
        return cells().size();
    }

    @Override
    public boolean contains(int row, int column) {
        return cell(row, column) != null;
    }

    @Override
    public boolean containsValue(@Nullable Object valueToFind) {
        return (valueToFind != null && values().contains(valueToFind));
    }

    @Override
    public @Nullable V get(int row, int column) {
        Cell<V> cell = cell(row, column);
        return (cell != null ? cell.getValue() : null);
    }

    @Override
    public @Nullable Cell<V> cell(int row, int column) {
        if (exists(row, column)) {
            for (Cell<V> cell : cells()) {
                if (cell.getRow() == row && cell.getColumn() == column) {
                    return cell;
                }
            }
        }
        return null;
    }

    //-----------------------------------------------------------------------
    @Override
    public ImmutableCollection<V> values() {
        Builder<V> builder = ImmutableList.builder();
        for (Cell<V> cell : cells()) {
            builder.add(cell.getValue());
        }
        return builder.build();
    }

    //-----------------------------------------------------------------------
    @Override
    public List<@Nullable V> row(int row) {
        Preconditions.checkElementIndex(row, rowCount(), "Row index");
        return new Inner<>(this, columnCount(), row, true);
    }

    @Override
    public List<List<@Nullable V>> rows() {
        return new Outer<>(this, rowCount(), columnCount(), true);
    }

    @Override
    public List<@Nullable V> column(int column) {
        Preconditions.checkElementIndex(column, columnCount(), "Column index");
        return new Inner<>(this, rowCount(), column, false);
    }

    @Override
    public List<List<@Nullable V>> columns() {
        return new Outer<>(this, columnCount(), rowCount(), false);
    }

    static class Outer<V> extends AbstractList<List<@Nullable V>> {
        private final Grid<V> grid;
        private final int size;
        private final int innerSize;
        private final boolean rows;

        Outer(Grid<V> grid, int size, int innerSize, boolean rows) {
            this.grid = grid;
            this.size = size;
            this.innerSize = innerSize;
            this.rows = rows;
        }

        @Override
        public int size() {
            return size;
        }

        @Override
        public List<@Nullable V> get(int index) {
            Preconditions.checkElementIndex(index, size);
            return new Inner<>(grid, innerSize, index, rows);
        }
    }

    static class Inner<V> extends AbstractList<@Nullable V> {
        private final Grid<V> grid;
        private final int size;
        private final int outerIndex;
        private final boolean rows;

        Inner(Grid<V> grid, int size, int outerIndex, boolean rows) {
            this.grid = grid;
            this.size = size;
            this.outerIndex = outerIndex;
            this.rows = rows;
        }

        @Override
        public int size() {
            return size;
        }

        @Override
        public @Nullable V get(int index) {
            Preconditions.checkElementIndex(index, size);
            if (rows) {
                return grid.get(outerIndex, index);
            } else {
                return grid.get(index, outerIndex);
            }
        }

        @Override
        public @Nullable V set(int index, @Nullable V newValue) {
            V old = get(index);
            if (rows) {
                if (newValue == null) {
                    grid.remove(outerIndex, index);
                } else {
                    grid.put(outerIndex, index, newValue);
                }
            } else {
                if (newValue == null) {
                    grid.remove(index, outerIndex);
                } else {
                    grid.put(index, outerIndex, newValue);
                }
            }
            return old;
        }
    }

    //-----------------------------------------------------------------------
    /**
     * Copies and validates all the cells of another grid, ready to be put into this grid.
     */
    final List<ImmutableCell<V>> copyCells(Grid<? extends V> grid) {
        //noinspection ConstantValue - validation
        if (grid == null) {
            throw new IllegalArgumentException("Grid must not be null");
        }
        List<ImmutableCell<V>> copies = new ArrayList<>();
        for (Cell<? extends V> cell : grid.cells()) {
            ImmutableCell<V> copy = ImmutableCell.copyOf(cell);
            if (!exists(copy.getRow(), copy.getColumn())) {
                throw new IndexOutOfBoundsException("Invalid row-column: " + copy.getRow() + "," + copy.getColumn());
            }
            //noinspection ConstantValue - validation
            if (copy.getValue() == null) {
                throw new IllegalArgumentException("Value must not be null");
            }
            copies.add(copy);
        }
        return copies;
    }

    /**
     * Copies the cells of a collection that could be present in this grid.
     */
    final Set<Cell<?>> snapshotCells(Collection<?> collection) {
        // The source may be a live view or reuse its iterator's cell.
        Set<Cell<?>> candidates = new HashSet<>();
        for (Object element : collection) {
            if (element instanceof Cell<?> cell) {
                int row = cell.getRow();
                int column = cell.getColumn();
                Object value = cell.getValue();
                //noinspection ConstantValue - defensive
                if (exists(row, column) && value != null) {
                    candidates.add(ImmutableCell.of(row, column, value));
                }
            }
        }
        return candidates;
    }

    //-----------------------------------------------------------------------
    @Override
    public boolean equals(@Nullable Object obj) {
        return obj == this ||
                (obj instanceof Grid<?> other &&
                        rowCount() == other.rowCount() &&
                        columnCount() == other.columnCount() &&
                        cells().equals(other.cells()));
    }

    @Override
    public int hashCode() {
        return rowCount() ^ Integer.rotateLeft(columnCount(), 16) ^ cells().hashCode();
    }

    @Override
    public String toString() {
        StringBuilder buf = new StringBuilder(size() * 16);
        buf.append('[').append(rowCount()).append('x').append(columnCount()).append(':');
        if (size() > 0) {
            for (Cell<V> cell : cells()) {
                buf.append(cell).append(',').append(' ');
            }
            buf.setLength(buf.length() - 2);
        }
        buf.append(']');
        return buf.toString();
    }

}
