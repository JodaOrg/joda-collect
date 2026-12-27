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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import org.joda.collect.grid.Grid.Cell;
import org.junit.Test;

/**
 * Test SparseGrid.
 */
public class TestSparseGrid extends AbstractTestMutableGrid {

    @Override
    protected Grid<String> create3x3() {
        return SparseGrid.create(3, 3);
    }

    @Override
    protected Grid<String> create(int rowCount, int columnCount) {
        return SparseGrid.create(rowCount, columnCount);
    }

    @Override
    protected Grid<String> create(Grid<String> grid) {
        return SparseGrid.create(grid);
    }

    @Test
    public void test_equals_sparseUsesOrderedIteration() {
        int[] comparisons = {0};
        Comparator<Cell<String>> comparator = (first, second) -> {
            comparisons[0]++;
            return AbstractCell.<String>comparator().compare(first, second);
        };
        SortedSet<Cell<String>> firstCells = new TreeSet<>(comparator);
        SortedSet<Cell<String>> secondCells = new TreeSet<>(comparator);
        SparseGrid<String> first = new SparseGrid<>(20, 20, firstCells);
        SparseGrid<String> second = new SparseGrid<>(20, 20, secondCells);
        for (int i = 0; i < 100; i++) {
            first.put(i / 20, i % 20, "value" + i);
            second.put(i / 20, i % 20, "value" + i);
        }
        comparisons[0] = 0;
        assertTrue(first.equals(second));
        assertEquals(0, comparisons[0]);
        assertEquals(first.hashCode(), second.hashCode());

        second.put(2, 2, "different");
        assertFalse(first.equals(second));
        assertFalse(second.equals(first));
        second.remove(2, 2);
        second.put(10, 10, "value42");
        assertFalse(first.equals(second));
        assertFalse(second.equals(first));
        assertFalse(first.equals(SparseGrid.create(20, 21)));
        assertTrue(first.equals(DenseGrid.create(first)));
        assertTrue(DenseGrid.create(first).equals(first));
    }

    @Test
    public void test_cells_rangeViews() {
        SparseGrid<String> grid = SparseGrid.create(3, 3);
        grid.put(0, 0, "first");
        grid.put(1, 0, "middle");
        grid.put(2, 0, "last");
        Cell<String> lower = ImmutableCell.of(1, 0, "bound");
        Cell<String> upper = ImmutableCell.of(2, 0, "bound");
        SortedSet<Cell<String>> range = grid.cells().tailSet(lower).headSet(upper);
        SortedSet<Cell<String>> sub = grid.cells().subSet(lower, upper);

        assertEquals(List.of(ImmutableCell.of(1, 0, "middle")), new ArrayList<>(range));
        assertTrue(range.contains(ImmutableCell.of(1, 0, "middle")));
        assertFalse(range.contains(ImmutableCell.of(1, 0, "wrong")));
        assertFalse(range.contains(ImmutableCell.of(0, 0, "first")));
        assertFalse(range.remove(ImmutableCell.of(1, 0, "wrong")));
        assertFalse(range.remove(ImmutableCell.of(0, 0, "first")));
        assertTrue(range.equals(sub));
        assertEquals(sub.hashCode(), range.hashCode());

        assertTrue(range.add(ImmutableCell.of(1, 0, "replacement")));
        assertEquals("replacement", grid.get(1, 0));
        assertTrue(sub.contains(ImmutableCell.of(1, 0, "replacement")));
        assertFalse(sub.contains(ImmutableCell.of(1, 0, "middle")));
        assertFalse(range.add(ImmutableCell.of(1, 0, "replacement")));
        assertTrue(range.add(ImmutableCell.of(1, 1, "new")));
        assertEquals("new", grid.get(1, 1));
        assertThrows(IllegalArgumentException.class, () -> range.add(ImmutableCell.of(0, 0, "outside")));
        assertEquals("first", grid.get(0, 0));
        range.clear();
        assertEquals(2, grid.size());
        assertEquals("first", grid.get(0, 0));
        assertEquals("last", grid.get(2, 0));
    }

    @Test
    public void test_cells_bulkOperations() {
        SparseGrid<String> grid = SparseGrid.create(3, 3);
        Cell<String> first = ImmutableCell.of(0, 0, "first");
        Cell<String> second = ImmutableCell.of(1, 0, "second");
        Cell<String> wrong = ImmutableCell.of(0, 0, "wrong");
        assertTrue(grid.cells().addAll(List.of(first, second)));
        assertFalse(grid.cells().containsAll(List.of(first, wrong)));
        assertFalse(grid.cells().equals(Set.of(wrong, second)));
        assertFalse(Set.of(wrong, second).equals(grid.cells()));
        assertFalse(grid.cells().removeAll(List.of(wrong)));
        assertEquals(2, grid.size());
        assertTrue(grid.cells().retainAll(Set.of(first)));
        assertEquals(Set.of(first), grid.cells());
        assertTrue(grid.cells().removeAll(grid.cells()));
        assertTrue(grid.isEmpty());
        assertThrows(NullPointerException.class, () -> grid.cells().removeAll(null));
    }

    @Test
    public void test_cells_add_validatesAndCopies() {
        SparseGrid<String> grid = SparseGrid.create(2, 2);
        assertThrows(IndexOutOfBoundsException.class, () -> grid.cells().add(ImmutableCell.of(2, 0, "outside")));
        MutableCell<String> mutable = new MutableCell<>(0, 0, "original");
        assertTrue(grid.cells().add(mutable));
        mutable.set(1, 1, "changed");
        assertEquals("original", grid.get(0, 0));
        assertFalse(grid.contains(1, 1));
    }

}
