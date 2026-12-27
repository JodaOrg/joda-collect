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

import com.google.common.base.Objects;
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
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Mutable implementation of the {@code Grid} data structure based on an array.
 * <p>
 * This uses one item of memory for each possible combination of row and column.
 *
 * @param <V> the type of the value
 * @author Stephen Colebourne
 */
public final class DenseGrid<V> extends AbstractGrid<V> implements Serializable {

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
    private int size;
    /**
     * The values.
     */
    private final @Nullable V[] values;

    //-----------------------------------------------------------------------
    /**
     * Creates an empty {@code DenseGrid} of the specified size.
     *
     * @param <V> the type of the value
     * @param rowCount  the number of rows, zero or greater
     * @param columnCount  the number of columns, zero or greater
     * @return the mutable grid, not null
     * @throws IllegalArgumentException if a count is negative or the grid is too large for dense storage
     */
    public static <V> DenseGrid<V> create(int rowCount, int columnCount) {
        return new DenseGrid<>(rowCount, columnCount);
    }

    /**
     * Creates a {@code DenseGrid} copying from another grid.
     *
     * @param <V> the type of the value
     * @param grid  the grid to copy, not null
     * @return the mutable grid, not null
     */
    @SuppressWarnings("unchecked")
    public static <V> DenseGrid<V> create(Grid<? extends V> grid) {
        //noinspection ConstantValue - validation
        if (grid == null) {
            throw new IllegalArgumentException("Grid must not be null");
        }
        if (grid instanceof DenseImmutableGrid) {
            return new DenseGrid<>((DenseImmutableGrid<V>) grid);
        }
        DenseGrid<V> created = DenseGrid.create(grid.rowCount(), grid.columnCount());
        created.putAll(grid);
        return created;
    }

    /**
     * Creates a {@code DenseGrid} copying from an array.
     * <p>
     * The row count and column count are derived from the maximum size of the array.
     * The grid is initialized from the non-null values.
     *
     * @param <V> the type of the value
     * @param array  the array, first by row, then by column
     * @return the mutable grid, not null
     */
    public static <V> DenseGrid<V> create(@Nullable V[][] array) {
        //noinspection ConstantValue - validation
        if (array == null) {
            throw new IllegalArgumentException("Array must not be null");
        }
        int rowCount = array.length;
        if (rowCount == 0) {
            return new DenseGrid<>(0, 0);
        }
        int columnCount = array[0].length;
        for (int i = 1; i < rowCount; i++) {
            columnCount = Math.max(columnCount, array[i].length);
        }
        DenseGrid<V> created = DenseGrid.create(rowCount, columnCount);
        for (int row = 0; row < array.length; row++) {
            @Nullable V[] rowValues = array[row];
            for (int column = 0; column < rowValues.length; column++) {
                V cellValue = rowValues[column];
                if (cellValue != null) {
                    created.values[row * columnCount + column] = cellValue;
                    created.size++;
                }
            }
        }
        return created;
    }

    //-----------------------------------------------------------------------
    /**
     * Restricted constructor.
     */
    @SuppressWarnings("unchecked")
    private DenseGrid(int rowCount, int columnCount) {
        int capacity = denseCapacity(rowCount, columnCount);
        this.rowCount = rowCount;
        this.columnCount = columnCount;
        this.values = (@Nullable V[]) new Object[capacity];
    }

    /**
     * Restricted constructor.
     */
    private DenseGrid(DenseImmutableGrid<V> grid) {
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
        private final DenseGrid<V> grid;

        Cells(DenseGrid<V> grid) {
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
        public Iterator<Cell<V>> iterator() {
            return new Iterator<>() {
                private int current = -1;

                @Override
                public boolean hasNext() {
                    for (int index = current + 1; index < grid.values.length; index++) {
                        if (grid.values[index] != null) {
                            return true;
                        }
                    }
                    return false;
                }
                @Override
                public Cell<V> next() {
                    for (int index = current + 1; index < grid.values.length; index++) {
                        V value = grid.values[index];
                        if (value != null) {
                            current = index;
                            return ImmutableCell.of(index / grid.columnCount, index % grid.columnCount, value);
                        }
                    }
                    throw new NoSuchElementException("No more elements");
                }
                @Override
                public void remove() {
                    if (current < 0) {
                        throw new IllegalStateException("Unable to remove, next() not called yet");
                    }
                    if (grid.values[current] == null) {
                        throw new IllegalStateException("Unable to remove, element has been removed");
                    }
                    grid.values[current] = null;
                    grid.size--;
                }
            };
        }

        @Override
        public boolean add(Cell<V> cell) {
            //noinspection ConstantValue - validation
            Preconditions.checkArgument(cell != null, "Cell must not be null");
            V old = grid.get(cell.getRow(), cell.getColumn());
            grid.put(cell.getRow(), cell.getColumn(), cell.getValue());
            return !Objects.equal(old, cell.getValue());
        }

        @Override
        public boolean remove(@Nullable Object obj) {
            if (obj == null) {
                return false;
            }
            Cell<?> cell = (Cell<?>) obj;
            Cell<V> existing = grid.cell(cell.getRow(), cell.getColumn());
            return existing != null && existing.equals(cell) &&
                    grid.remove(cell.getRow(), cell.getColumn());
        }

        @Override
        public boolean removeAll(Collection<?> collection) {
            boolean changed = false;
            for (Cell<?> candidate : grid.snapshotCells(collection)) {
                changed |= remove(candidate);
            }
            return changed;
        }

        @Override
        public boolean retainAll(Collection<?> collection) {
            Set<Cell<?>> candidates = grid.snapshotCells(collection);
            return removeIf(cell -> !candidates.contains(cell));
        }

        @Override
        public void clear() {
            grid.clear();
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
        private final DenseGrid<V> grid;
        private final int size;
        private final int gap;
        private final int innerSize;
        private final int innerGap;

        Outer(DenseGrid<V> grid, int size, int gap, int innerSize, int innerGap) {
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
        private final DenseGrid<V> grid;
        private final int size;
        private final int offset;
        private final int gap;

        Inner(DenseGrid<V> grid, int offset, int size, int gap) {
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

        @Override
        public @Nullable V set(int index, @Nullable V newValue) {
            Preconditions.checkElementIndex(index, size);
            int arrayIndex = index * gap + offset;
            V old = grid.values[arrayIndex];
            grid.values[arrayIndex] = newValue;
            if (old == null && newValue != null) {
                grid.size++;
            } else if (old != null && newValue == null) {
                grid.size--;
            }
            return old;
        }
    }

    //-----------------------------------------------------------------------
    @Override
    public void clear() {
        Arrays.fill(values, null);
        size = 0;
    }

    @Override
    public void put(int row, int column, V value) {
        if (!exists(row, column)) {
            throw new IndexOutOfBoundsException("Invalid row-column: " + row + "," + column);
        }
        //noinspection ConstantValue - validation
        if (value == null) {
            throw new IllegalArgumentException("Value must not be null");
        }
        Object current = values[row * columnCount + column];
        values[row * columnCount + column] = value;
        if (current == null) {
            size++;
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * All source cells are validated before the grid is changed.
     */
    @Override
    public void putAll(Grid<? extends V> grid) {
        for (Cell<V> cell : copyCells(grid)) {
            put(cell.getRow(), cell.getColumn(), cell.getValue());
        }
    }

    @Override
    public boolean remove(int row, int column) {
        V current = get(row, column);
        if (current != null) {
            values[row * columnCount + column] = null;
            size--;
            return true;
        }
        return false;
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
                (obj instanceof DenseGrid<?> other &&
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
