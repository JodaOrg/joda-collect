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

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamField;
import java.io.Serial;
import java.io.Serializable;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/**
 * Mutable implementation of the {@code Grid} data structure based on an ordered map.
 * <p>
 * This uses memory for each cell that is present, not for each possible combination of row and column.
 *
 * @param <V> the type of the value
 * @author Stephen Colebourne
 */
public final class SparseGrid<V> extends AbstractGrid<V> implements Serializable {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;
    /** Serialized fields, where unshared prevents the stream retaining a reference to the mutable content. */
    @Serial
    private static final ObjectStreamField[] serialPersistentFields = {
            new ObjectStreamField("rowCount", int.class),
            new ObjectStreamField("columnCount", int.class),
            new ObjectStreamField("cells", SortedMap.class, true)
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
     * The cells, keyed by row then column.
     */
    private final SortedMap<Long, Cell<V>> cells;

    //-----------------------------------------------------------------------
    /**
     * Creates an empty {@code SparseGrid} of the specified row-column count.
     *
     * @param <R> the type of the value
     * @param rowCount  the number of rows, zero or greater
     * @param columnCount  the number of columns, zero or greater
     * @return the mutable grid, not null
     */
    public static <R> SparseGrid<R> create(int rowCount, int columnCount) {
        return new SparseGrid<>(rowCount, columnCount, new TreeMap<>());
    }

    /**
     * Creates a {@code SparseGrid} copying from another grid.
     *
     * @param <R> the type of the value
     * @param grid  the grid to copy, not null
     * @return the mutable grid, not null
     */
    public static <R> SparseGrid<R> create(Grid<? extends R> grid) {
        //noinspection ConstantValue - validation
        if (grid == null) {
            throw new IllegalArgumentException("Grid must not be null");
        }
        SparseGrid<R> created = SparseGrid.create(grid.rowCount(), grid.columnCount());
        created.putAll(grid);
        return created;
    }

    //-----------------------------------------------------------------------
    /**
     * Restricted constructor.
     */
    SparseGrid(int rowCount, int columnCount, SortedMap<Long, Cell<V>> data) {
        validateCounts(rowCount, columnCount);
        this.rowCount = rowCount;
        this.columnCount = columnCount;
        this.cells = data;
    }

    @Serial
    private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
        input.defaultReadObject();
        validateStreamCounts(rowCount, columnCount);
        if (cells == null || cells.getClass() != TreeMap.class || cells.comparator() != null) {
            throw new InvalidObjectException("Invalid sparse grid cells");
        }
        // reference checks need no cell state, so reject before anything can use the grid
        int count = 0;
        Long previous = null;
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) cells).entrySet()) {
            if (!(entry.getKey() instanceof Long key) || !(entry.getValue() instanceof ImmutableCell<?>) ||
                    (previous != null && key <= previous)) {
                throw new InvalidObjectException("Invalid sparse grid cell");
            }
            previous = key;
            count++;
        }
        // TreeMap does not validate the size it reads from the stream
        if (count != cells.size()) {
            throw new InvalidObjectException("Invalid sparse grid size");
        }
        // in a cyclic graph the cell state may not be fully read yet
        input.registerValidation(this::validateStreamCells, 0);
    }

    private void validateStreamCells() throws InvalidObjectException {
        for (Map.Entry<Long, Cell<V>> entry : cells.entrySet()) {
            Cell<V> cell = entry.getValue();
            if (!exists(cell.getRow(), cell.getColumn()) || cell.getValue() == null ||
                    entry.getKey() != key(cell)) {
                throw new InvalidObjectException("Invalid sparse grid cell");
            }
        }
    }

    private static long key(Cell<?> cell) {
        return key(cell.getRow(), cell.getColumn());
    }

    // orders by row then column, including negative indices which may be used as range bounds
    private static long key(int row, int column) {
        return ((long) row << 32) | Integer.toUnsignedLong(column ^ Integer.MIN_VALUE);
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
        return cells.size();
    }

    @Override
    public @Nullable Cell<V> cell(int row, int column) {
        if (exists(row, column)) {
            return cells.get(key(row, column));
        }
        return null;
    }

    //-----------------------------------------------------------------------
    /**
     * Gets a live, row-then-column ordered view of the cells.
     * <p>
     * The ordering compares coordinates only and is inconsistent with cell equality.
     * Equality with other sorted sets using this ordering may therefore be asymmetric.
     * Adding a cell at an occupied coordinate replaces the previous cell.
     *
     * @return the ordered set of cells
     */
    @Override
    public SortedSet<Cell<V>> cells() {
        // it is unfortunate that this returns SortedSet, as OrderedSet would be a better choice
        return new Cells(cells);
    }

    // this ensures that cells().equals(cells()) works correctly by including the value in the comparison
    // thus SortedSet is implemented for ordering only
    private final class Cells extends AbstractSet<Cell<V>> implements SortedSet<Cell<V>> {
        private final SortedMap<Long, Cell<V>> delegate;

        private Cells(SortedMap<Long, Cell<V>> delegate) {
            this.delegate = delegate;
        }

        @Override
        public int size() {
            return delegate.size();
        }

        @Override
        public boolean isEmpty() {
            return delegate.isEmpty();
        }

        @Override
        public Iterator<Cell<V>> iterator() {
            return delegate.values().iterator();
        }

        @Override
        public boolean add(Cell<V> element) {
            ImmutableCell<V> copy = ImmutableCell.copyOf(element).validateCounts(rowCount, columnCount);
            Long key = key(copy);
            if (copy.equals(delegate.get(key))) {
                return false;
            }
            delegate.put(key, copy);
            return true;
        }

        @Override
        public boolean contains(@Nullable Object obj) {
            if (obj == null) {
                return false;
            }
            Cell<?> cell = (Cell<?>) obj;
            Cell<V> existing = delegate.get(key(cell));
            return existing != null && existing.equals(cell);
        }

        @Override
        public boolean remove(@Nullable Object obj) {
            if (!contains(obj)) {
                return false;
            }
            delegate.remove(key((Cell<?>) obj));
            return true;
        }

        @Override
        public void clear() {
            delegate.clear();
        }

        @Override
        public boolean removeAll(Collection<?> collection) {
            Objects.requireNonNull(collection);
            if (collection.isEmpty() || isEmpty()) {
                return false;
            }
            Set<Cell<?>> candidates = snapshotCells(collection);
            if (candidates.isEmpty()) {
                return false;
            }
            boolean changed = false;
            int remaining = candidates.size();
            // probe to find which collection is the smallest
            Iterator<Cell<V>> probe = iterator();
            while (remaining > 0 && probe.hasNext()) {
                probe.next();
                remaining--;
            }
            if (remaining == 0 && probe.hasNext()) {
                for (Cell<?> candidate : candidates) {
                    changed |= remove(candidate);
                }
                return changed;
            }
            Iterator<Cell<V>> it = iterator();
            while (it.hasNext()) {
                if (candidates.contains(it.next())) {
                    it.remove();
                    changed = true;
                }
            }
            return changed;
        }

        @Override
        public boolean retainAll(Collection<?> collection) {
            Objects.requireNonNull(collection);
            if (isEmpty()) {
                return false;
            }
            Set<Cell<?>> candidates = snapshotCells(collection);
            boolean changed = false;
            Iterator<Cell<V>> it = iterator();
            while (it.hasNext()) {
                if (!candidates.contains(it.next())) {
                    it.remove();
                    changed = true;
                }
            }
            return changed;
        }

        //-----------------------------------------------------------------------
        @Override
        public Comparator<? super Cell<V>> comparator() {
            return AbstractCell.comparator();
        }

        @Override
        public Cell<V> first() {
            return delegate.get(delegate.firstKey());
        }

        @Override
        public Cell<V> last() {
            return delegate.get(delegate.lastKey());
        }

        @Override
        public SortedSet<Cell<V>> headSet(Cell<V> toElement) {
            return new Cells(delegate.headMap(key(toElement)));
        }

        @Override
        public SortedSet<Cell<V>> tailSet(Cell<V> fromElement) {
            return new Cells(delegate.tailMap(key(fromElement)));
        }

        @Override
        public SortedSet<Cell<V>> subSet(Cell<V> fromElement, Cell<V> toElement) {
            return new Cells(delegate.subMap(key(fromElement), key(toElement)));
        }
    }

    //-----------------------------------------------------------------------
    @Override
    public void clear() {
        cells.clear();
    }

    @Override
    public void put(int row, int column, V value) {
        if (!exists(row, column)) {
            throw new IndexOutOfBoundsException("Invalid row-column: " + row + "," + column);
        }
        cells.put(key(row, column), ImmutableCell.of(row, column, value));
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
        if (exists(row, column)) {
            return cells.remove(key(row, column)) != null;
        }
        return false;
    }

    //-----------------------------------------------------------------------
    @Override
    public boolean equals(@Nullable Object obj) {
        if (obj == this) {
            return true;
        }
        if (obj instanceof SparseGrid<?> other) {
            if (rowCount != other.rowCount || columnCount != other.columnCount || size() != other.size()) {
                return false;
            }
            Iterator<Cell<V>> first = cells.values().iterator();
            Iterator<? extends Cell<?>> second = other.cells.values().iterator();
            while (first.hasNext()) {
                if (!first.next().equals(second.next())) {
                    return false;
                }
            }
            return true;
        }
        return super.equals(obj);
    }

    @Override
    public int hashCode() {
        return super.hashCode();
    }

}
