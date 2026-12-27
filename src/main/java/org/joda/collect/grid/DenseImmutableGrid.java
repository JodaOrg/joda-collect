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
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamField;
import java.io.Serial;
import java.io.Serializable;
import java.util.AbstractList;
import java.util.AbstractSet;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Immutable implementation of the {@code Grid} data structure based on an array.
 * <p>
 * This uses one item of memory for each possible combination of row and column.
 *
 * @param <V> the type of the value
 * @author Stephen Colebourne
 */
final class DenseImmutableGrid<V> extends ImmutableGrid<V> implements Serializable {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;
    /** Serialized fields, where unshared prevents the stream retaining a reference to the mutable content. */
    @Serial
    private static final ObjectStreamField[] serialPersistentFields = {
            new ObjectStreamField("rowCount", int.class),
            new ObjectStreamField("columnCount", int.class),
            new ObjectStreamField("size", int.class),
            new ObjectStreamField("values", Object[].class, true)
    };

    /**
     * The number of rows.
     */
    private final int rowCount;
    /**
     * The number of columns.
     */
    private final int columnCount;
    /**
     * The size.
     */
    private final int size;
    /**
     * The values.
     */
    private final @Nullable V[] values;

    //-----------------------------------------------------------------------
    /**
     * Creates a {@code DenseImmutableGrid} copying from another grid.
     *
     * @param <V> the type of the value
     * @param grid  the grid to copy, not null
     * @return the immutable grid, not null
     */
    @SuppressWarnings("unchecked")
    static <V> DenseImmutableGrid<V> create(Grid<? extends V> grid) {
        //noinspection ConstantValue - validation
        if (grid == null) {
            throw new IllegalArgumentException("Grid must not be null");
        }
        if (grid instanceof DenseGrid) {
            return new DenseImmutableGrid<>((DenseGrid<V>) grid);
        }
        int rowCount = grid.rowCount();
        int columnCount = grid.columnCount();
        int capacity = denseCapacity(rowCount, columnCount);
        @Nullable V[] values = (@Nullable V[]) new Object[capacity];
        int size = 0;
        for (Cell<? extends V> cell : grid.cells()) {
            ImmutableCell<V> copy = ImmutableCell.<V>copyOf(cell).validateCounts(rowCount, columnCount);
            int index = copy.getRow() * columnCount + copy.getColumn();
            if (values[index] != null) {
                throw new IllegalArgumentException("Duplicate row-column: " + copy.getRow() + "," + copy.getColumn());
            }
            values[index] = copy.getValue();
            size++;
        }
        return new DenseImmutableGrid<>(rowCount, columnCount, size, values);
    }

    //-----------------------------------------------------------------------
    /**
     * Restricted constructor.
     */
    private DenseImmutableGrid(int rowCount, int columnCount, int size, @Nullable V[] values) {
        validateCounts(rowCount, columnCount);
        this.rowCount = rowCount;
        this.columnCount = columnCount;
        this.size = size;
        this.values = values;
    }

    /**
     * Restricted constructor.
     */
    DenseImmutableGrid(DenseGrid<V> grid) {
        this.rowCount = grid.rowCount();
        this.columnCount = grid.columnCount();
        this.size = grid.size();
        this.values = grid.valuesArray();
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        validateDenseStream(rowCount, columnCount, size, values);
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

    @Override
    public int size() {
        return size;
    }

    @Override
    public boolean contains(int row, int column) {
        if (exists(row, column)) {
            return values[row * columnCount + column] != null;
        }
        return false;
    }

    @Override
    public boolean containsValue(@Nullable Object valueToFind) {
        if (valueToFind != null) {
            for (Object value : values) {
                if (valueToFind.equals(value)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public @Nullable V get(int row, int column) {
        if (exists(row, column)) {
            return values[row * columnCount + column];
        }
        return null;
    }

    @Override
    public @Nullable Cell<V> cell(int row, int column) {
        V value = get(row, column);
        return (value != null ? ImmutableCell.of(row, column, value) : null);
    }

    //-----------------------------------------------------------------------
    @Override
    public Set<Cell<V>> cells() {
        return new Cells<>(this);
    }

    /**
     * View onto the grid.
     */
    static class Cells<V> extends AbstractSet<Cell<V>> {
        private final DenseImmutableGrid<V> grid;

        Cells(DenseImmutableGrid<V> grid) {
            this.grid = grid;
        }

        @Override
        public int size() {
            return grid.size;
        }

        @Override
        public boolean contains(@Nullable Object obj) {
            if (obj == null) {
                return false;
            }
            Cell<?> cell = (Cell<?>) obj;
            Object value = cell.getValue();
            //noinspection ConstantValue - defensive
            return value != null && value.equals(grid.get(cell.getRow(), cell.getColumn()));
        }

        @Override
        public boolean remove(@Nullable Object obj) {
            throw new UnsupportedOperationException("Immutable");
        }

        @Override
        public Iterator<Cell<V>> iterator() {
            return new Iterator<>() {
                private int count;
                private int current = -1;

                @Override
                public boolean hasNext() {
                    return (count < grid.size);
                }
                @Override
                public Cell<V> next() {
                    if (!hasNext()) {
                        throw new NoSuchElementException("No more elements");
                    }
                    for (int index = current + 1; index < grid.values.length; index++) {
                        V value = grid.values[index];
                        if (value != null) {
                            current = index;
                            count++;
                            return ImmutableCell.of(index / grid.columnCount, index % grid.columnCount, value);
                        }
                    }
                    throw new NoSuchElementException("No more elements");
                }
                @Override
                public void remove() {
                    throw new UnsupportedOperationException("Immutable");
                }
            };
        }
    }

    //-----------------------------------------------------------------------
    @Override
    @SuppressWarnings("unchecked")
    public ImmutableCollection<V> values() {
        Object[] array = new Object[size];
        int index = 0;
        for (Object object : values) {
            if (object != null) {
                array[index++] = object;
            }
        }
        return ImmutableList.copyOf((V[]) array);
    }

    //-----------------------------------------------------------------------
    @Override
    public List<@Nullable V> row(int row) {
        Preconditions.checkElementIndex(row, rowCount(), "Row index");
        int base = row * columnCount;
        return new Inner<>(this, base, columnCount, 1);
    }

    @Override
    public List<List<@Nullable V>> rows() {
        return new Outer<>(this, rowCount, columnCount, columnCount, 1);
    }

    @Override
    public List<@Nullable V> column(int column) {
        Preconditions.checkElementIndex(column, columnCount(), "Column index");
        return new Inner<>(this, column, rowCount, columnCount);
    }

    @Override
    public List<List<@Nullable V>> columns() {
        return new Outer<>(this, columnCount, 1, rowCount, columnCount);
    }

    static class Outer<V> extends AbstractList<List<@Nullable V>> {
        private final DenseImmutableGrid<V> grid;
        private final int size;
        private final int gap;
        private final int innerSize;
        private final int innerGap;

        Outer(DenseImmutableGrid<V> grid, int size, int gap, int innerSize, int innerGap) {
            this.grid = grid;
            this.size = size;
            this.gap = gap;
            this.innerSize = innerSize;
            this.innerGap = innerGap;
        }

        @Override
        public int size() {
            return size;
        }

        @Override
        public List<@Nullable V> get(int index) {
            Preconditions.checkElementIndex(index, size);
            int base = index * gap;
            return new Inner<>(grid, base, innerSize, innerGap);
        }
    }

    static class Inner<V> extends AbstractList<@Nullable V> {
        private final DenseImmutableGrid<V> grid;
        private final int size;
        private final int offset;
        private final int gap;

        Inner(DenseImmutableGrid<V> grid, int offset, int size, int gap) {
            this.grid = grid;
            this.size = size;
            this.offset = offset;
            this.gap = gap;
        }

        @Override
        public int size() {
            return size;
        }

        @Override
        public @Nullable V get(int index) {
            Preconditions.checkElementIndex(index, size);
            int arrayIndex = index * gap + offset;
            return grid.values[arrayIndex];
        }
    }

    //-----------------------------------------------------------------------
    /**
     * Returns a clone of the internal array.
     *
     * @return the array, not null
     */
    @Nullable V[] valuesArray() {
        return values.clone();
    }

    //-----------------------------------------------------------------------
    @Override
    public boolean equals(@Nullable Object obj) {
        return obj == this ||
                (obj instanceof DenseImmutableGrid<?> other &&
                        rowCount == other.rowCount &&
                        columnCount == other.columnCount &&
                        Arrays.equals(values, other.values)) ||
                super.equals(obj);
    }

    @Override
    public int hashCode() {
        int hash = 0;
        for (int i = 0; i < values.length; i++) {
            Object value = values[i];
            if (value != null) {
                int row = i / columnCount;
                int column = i % columnCount;
                hash += (row ^ Integer.rotateLeft(column, 16) ^ value.hashCode());
            }
        }
        return rowCount ^ Integer.rotateLeft(columnCount, 16) ^ hash;
    }

}
