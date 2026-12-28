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

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable implementation of the {@code Grid} data structure.
 * <p>
 * Immutability applies to the grid structure, not to its values, which are stored by reference.
 * The values must retain stable equality and hash codes as specified by {@link Grid}.
 *
 * @param <V> the type of the value
 * @author Stephen Colebourne
 */
public abstract class ImmutableGrid<V> extends AbstractGrid<V> {

    /**
     * Obtains an empty immutable grid with zero row-column count.
     *
     * @param <R> the type of the value
     * @return the empty immutable grid, not null
     */
    public static <R> ImmutableGrid<R> of() {
        return new EmptyGrid<>();
    }

    /**
     * Obtains an empty immutable grid of the specified row-column count.
     *
     * @param <R> the type of the value
     * @param rowCount  the number of rows, zero or greater
     * @param columnCount  the number of columns, zero or greater
     * @return the empty immutable grid, not null
     */
    public static <R> ImmutableGrid<R> of(int rowCount, int columnCount) {
        return new EmptyGrid<>(rowCount, columnCount);
    }

    /**
     * Obtains an immutable grid with row-column count 1x1 and a single cell.
     * <p>
     * The single cell is at row zero column zero.
     *
     * @param <R> the type of the value
     * @param value  the value of the single cell, not null
     * @return the immutable grid, not null
     */
    public static <R> ImmutableGrid<R> of(R value) {
        return new SingletonGrid<>(1, 1, 0, 0, value);
    }

    /**
     * Obtains an immutable grid of the specified row-column count with a single cell.
     *
     * @param <R> the type of the value
     * @param rowCount  the number of rows, zero or greater
     * @param columnCount  the number of columns, zero or greater
     * @param row  the row of the single cell, zero or greater
     * @param column  the column of the single cell, zero or greater
     * @param value  the value of the single cell, not null
     * @return the immutable grid, not null
     */
    public static <R> ImmutableGrid<R> of(int rowCount, int columnCount, int row, int column, R value) {
        return new SingletonGrid<>(rowCount, columnCount, row, column, value);
    }

    //-----------------------------------------------------------------------
    /**
     * Obtains an immutable grid with one cell.
     *
     * @param <R> the type of the value
     * @param rowCount  the number of rows, zero or greater
     * @param columnCount  the number of columns, zero or greater
     * @param cell  the cell that the grid should contain, not null
     * @return the immutable grid, not null
     * @throws IndexOutOfBoundsException if either index is less than zero
     */
    public static <R> ImmutableGrid<R> copyOf(int rowCount, int columnCount, Cell<R> cell) {
        //noinspection ConstantValue - validation
        if (cell == null) {
            throw new IllegalArgumentException("Cell must not be null");
        }
        return new SingletonGrid<>(rowCount, columnCount, cell);
    }

    /**
     * Obtains an immutable grid by copying a set of cells.
     * <p>
     * Cells may be supplied in any order, but must have distinct coordinates.
     *
     * @param <R> the type of the value
     * @param rowCount  the number of rows, zero or greater
     * @param columnCount  the number of columns, zero or greater
     * @param cells  the cells to copy, not null
     * @return the immutable grid, not null
     * @throws IndexOutOfBoundsException if either index is less than zero
     * @throws IllegalArgumentException if two cells have the same coordinates
     */
    public static <R> ImmutableGrid<R> copyOf(int rowCount, int columnCount, Iterable<? extends Cell<R>> cells) {
        //noinspection ConstantValue - validation
        if (cells == null) {
            throw new IllegalArgumentException("Cells must not be null");
        }
        SparseImmutableGrid<R> copy = new SparseImmutableGrid<>(rowCount, columnCount, cells);
        return copy.isEmpty() ? new EmptyGrid<>(rowCount, columnCount) : copy;
    }

    /**
     * Obtains an immutable grid by copying a set of cells, deriving the row and column count.
     * <p>
     * The row and column counts are calculated as one more than the maximum row and column specified.
     * An index of {@link Integer#MAX_VALUE} is rejected because the corresponding count
     * cannot be represented as an {@code int}.
     * Cells may be supplied in any order, but must have distinct coordinates.
     *
     * @param <R> the type of the value
     * @param cells  the cells to copy, not null
     * @return the immutable grid, not null
     * @throws IndexOutOfBoundsException if either index is less than zero
     * @throws IllegalArgumentException if two cells have the same coordinates or either index is {@code Integer.MAX_VALUE}
     */
    public static <R> ImmutableGrid<R> copyOfDeriveCounts(Iterable<? extends Cell<R>> cells) {
        //noinspection ConstantValue - validation
        if (cells == null) {
            throw new IllegalArgumentException("Cells must not be null");
        }
        List<Cell<R>> copies = new ArrayList<>();
        int rowCount = 0;
        int columnCount = 0;
        for (Cell<R> cell : cells) {
            ImmutableCell<R> copy = ImmutableCell.copyOf(cell);
            copies.add(copy);
            rowCount = Math.max(rowCount, copy.getRow());
            columnCount = Math.max(columnCount, copy.getColumn());
        }
        if (copies.isEmpty()) {
            return new EmptyGrid<>();
        }
        if (rowCount == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Row count cannot be derived from row index: " + rowCount);
        }
        if (columnCount == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Column count cannot be derived from column index: " + columnCount);
        }
        return new SparseImmutableGrid<>(rowCount + 1, columnCount + 1, copies);
    }

    //-----------------------------------------------------------------------
    /**
     * Obtains an immutable grid by copying another grid.
     * <p>
     * If you need to change the row-column count, use {@link #copyOf(int, int, Iterable)}
     * passing in the set of cells from the grid.
     *
     * @param <R> the type of the value
     * @param grid  the grid to copy, not null
     * @return the immutable grid, not null
     * @throws IndexOutOfBoundsException if either index is less than zero
     * @throws IllegalArgumentException if two cells have the same coordinates
     */
    public static <R> ImmutableGrid<R> copyOf(Grid<R> grid) {
        //noinspection ConstantValue - validation
        if (grid == null) {
            throw new IllegalArgumentException("Grid must not be null");
        }
        if (grid instanceof ImmutableGrid) {
            return (ImmutableGrid<R>) grid;
        }
        validateCounts(grid.rowCount(), grid.columnCount());
        if (grid.isEmpty()) {
            return new EmptyGrid<>(grid.rowCount(), grid.columnCount());
        }
        if (grid.size() == 1) {
            Cell<R> cell = grid.cells().iterator().next();
            return new SingletonGrid<>(grid.rowCount(), grid.columnCount(), cell);
        }
        long capacity = (long) grid.rowCount() * grid.columnCount();
        if (capacity <= Integer.MAX_VALUE && grid.size() >= capacity / 2) {
            return DenseImmutableGrid.create(grid);
        }
        return new SparseImmutableGrid<>(grid);
    }

    //-----------------------------------------------------------------------
    /**
     * Restricted constructor.
     */
    ImmutableGrid() {
    }

    //-----------------------------------------------------------------------
    /**
     * {@inheritDoc}
     * @deprecated Grid is read-only
     */
    @Deprecated
    @Override
    public void clear() {
        throw new UnsupportedOperationException("Grid is read-only");
    }

    /**
     * {@inheritDoc}
     * @deprecated Grid is read-only
     */
    @Deprecated
    @Override
    public void put(int row, int column, V value) {
        throw new UnsupportedOperationException("Grid is read-only");
    }

    /**
     * {@inheritDoc}
     * @deprecated Grid is read-only
     */
    @Deprecated
    @Override
    public void putAll(Grid<? extends V> grid) {
        throw new UnsupportedOperationException("Grid is read-only");
    }

    /**
     * {@inheritDoc}
     * @deprecated Grid is read-only
     */
    @Deprecated
    @Override
    public boolean remove(int row, int column) {
        throw new UnsupportedOperationException("Grid is read-only");
    }

}
