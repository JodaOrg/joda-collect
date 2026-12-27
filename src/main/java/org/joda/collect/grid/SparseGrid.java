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

import com.google.common.collect.ForwardingSortedSet;
import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;

/**
 * Mutable implementation of the {@code Grid} data structure based on hashing.
 *
 * @param <V> the type of the value
 * @author Stephen Colebourne
 */
public final class SparseGrid<V> extends AbstractGrid<V> implements Serializable {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * The row count.
     */
    private final int rowCount;
    /**
     * The column count.
     */
    private final int columnCount;
    /**
     * The cells.
     */
    private final SortedSet<Cell<V>> cells;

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
        return new SparseGrid<>(rowCount, columnCount, new TreeSet<>(AbstractCell.comparator()));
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
    SparseGrid(int rowCount, int columnCount, SortedSet<Cell<V>> data) {
        validateCounts(rowCount, columnCount);
        this.rowCount = rowCount;
        this.columnCount = columnCount;
        this.cells = data;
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
            SortedSet<Cell<V>> tail = cells.tailSet(finder(row, column));
            if (!tail.isEmpty()) {
                Cell<V> cell = tail.first();
                if (cell.getRow() == row && cell.getColumn() == column) {
                    return cell;
                }
            }
        }
        return null;
    }

    //-----------------------------------------------------------------------

    /**
     * Gets a live, row-then-column ordered view of the cells.
     * <p>
     * The ordering compares coordinates only and is inconsistent with cell equality.
     * Adding a cell at an occupied coordinate replaces the previous cell.
     *
     * @return the ordered set of cells
     */
    @Override
    public SortedSet<Cell<V>> cells() {
        return new Cells(cells);
    }

    // this ensures that cells().equals(cells()) works correctly by including the value in the comparison
    // thus SortedSet is implemented for ordering only
    private final class Cells extends ForwardingSortedSet<Cell<V>> {
        private final SortedSet<Cell<V>> delegate;

        private Cells(SortedSet<Cell<V>> delegate) {
            this.delegate = delegate;
        }

        @Override
        protected SortedSet<Cell<V>> delegate() {
            return delegate;
        }

        @Override
        public boolean add(Cell<V> element) {
            ImmutableCell<V> copy = ImmutableCell.copyOf(element).validateCounts(rowCount, columnCount);
            Cell<V> existing = SparseGrid.this.cell(copy.getRow(), copy.getColumn());
            if (existing != null && delegate.contains(existing)) {
                if (existing.equals(copy)) {
                    return false;
                }
                delegate.remove(existing);
            }
            return delegate.add(copy);
        }

        @Override
        public boolean addAll(Collection<? extends Cell<V>> collection) {
            return standardAddAll(collection);
        }

        @Override
        public boolean contains(@Nullable Object obj) {
            if (obj == null) {
                return false;
            }
            Cell<?> cell = (Cell<?>) obj;
            Cell<V> existing = SparseGrid.this.cell(cell.getRow(), cell.getColumn());
            return existing != null && existing.equals(cell) && delegate.contains(existing);
        }

        @Override
        public boolean containsAll(Collection<?> collection) {
            return standardContainsAll(collection);
        }

        @Override
        public boolean remove(@Nullable Object obj) {
            if (obj == null) {
                return false;
            }
            Cell<?> cell = (Cell<?>) obj;
            Cell<V> existing = SparseGrid.this.cell(cell.getRow(), cell.getColumn());
            return existing != null && existing.equals(cell) && delegate.remove(existing);
        }

        @Override
        public boolean removeAll(Collection<?> collection) {
            Objects.requireNonNull(collection);
            if (collection.isEmpty() || isEmpty()) {
                return false;
            }
            // Snapshot cells because the source may be a live view or reuse its iterator's cell.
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
            return standardRetainAll(collection);
        }

        @Override
        @SuppressWarnings("EqualsDoesntCheckParameterClass")  // standardEquals covers this
        public boolean equals(@Nullable Object obj) {
            return standardEquals(obj);
        }

        @Override
        public int hashCode() {
            return standardHashCode();
        }

        @Override
        public SortedSet<Cell<V>> headSet(Cell<V> toElement) {
            return new Cells(delegate.headSet(toElement));
        }

        @Override
        public SortedSet<Cell<V>> tailSet(Cell<V> fromElement) {
            return new Cells(delegate.tailSet(fromElement));
        }

        @Override
        public SortedSet<Cell<V>> subSet(Cell<V> fromElement, Cell<V> toElement) {
            return new Cells(delegate.subSet(fromElement, toElement));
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
        Cell<V> cell = ImmutableCell.of(row, column, value);
        cells.remove(cell);
        cells.add(cell);
    }

    /**
     * {@inheritDoc}
     * <p>
     * All source cells are validated before the grid is changed.
     */
    @Override
    public void putAll(Grid<? extends V> grid) {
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
        for (Cell<V> cell : copies) {
            put(cell.getRow(), cell.getColumn(), cell.getValue());
        }
    }

    @Override
    public boolean remove(int row, int column) {
        if (exists(row, column)) {
            Set<Cell<V>> tail = cells.tailSet(finder(row, column));
            if (!tail.isEmpty()) {
                Iterator<Cell<V>> it = tail.iterator();
                Cell<V> cell = it.next();
                if (cell.getRow() == row && cell.getColumn() == column) {
                    it.remove();
                    return true;
                }
            }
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
            Iterator<Cell<V>> first = cells.iterator();
            Iterator<? extends Cell<?>> second = other.cells.iterator();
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
