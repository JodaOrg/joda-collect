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
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.common.collect.ForwardingCollection;
import com.google.common.collect.ForwardingSortedMap;
import java.io.InvalidObjectException;
import java.lang.reflect.Field;
import java.util.AbstractCollection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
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
    public void test_isFull_largeCapacity() {
        SparseGrid<String> grid = SparseGrid.create(65536, 65536);
        assertFalse(grid.isFull());
        grid.put(0, 0, "value");
        assertFalse(grid.isFull());
        assertTrue(SparseGrid.create(0, Integer.MAX_VALUE).isFull());
        SparseGrid<String> singleton = SparseGrid.create(1, 1);
        singleton.put(0, 0, "value");
        assertTrue(singleton.isFull());
    }

    @Test
    public void test_putAll_replacesAndCopiesReusedCells() {
        DenseGrid<String> source = DenseGrid.create(2, 2);
        source.put(0, 0, "new");
        source.put(1, 1, "other");
        SparseGrid<String> grid = SparseGrid.create(2, 2);
        grid.put(0, 0, "old");
        grid.putAll(source);
        assertEquals(2, grid.size());
        assertEquals("new", grid.get(0, 0));
        assertEquals("other", grid.get(1, 1));
    }

    @Test
    public void test_putAll_rejectsCellsOutsideTarget() {
        SparseGrid<String> grid = SparseGrid.create(2, 2);
        grid.put(0, 0, "existing");
        Grid<String> badRow = ImmutableGrid.of(3, 3, 2, 0, "outside");
        Grid<String> badColumn = ImmutableGrid.of(3, 3, 0, 2, "outside");
        assertThrows(IndexOutOfBoundsException.class, () -> grid.putAll(badRow));
        assertThrows(IndexOutOfBoundsException.class, () -> grid.putAll(badColumn));
        assertEquals(1, grid.size());
        assertEquals("existing", grid.get(0, 0));
        assertFalse(grid.contains(2, 0));
        assertFalse(grid.contains(0, 2));
    }

    @Test
    public void test_putAll_prevalidatesMalformedImmutableCells() {
        SparseGrid<String> grid = SparseGrid.create(2, 2);
        grid.put(0, 0, "existing");
        SortedMap<Long, Cell<String>> cells = new TreeMap<>();
        cells.put(0L, ImmutableCell.of(0, 0, "replacement"));
        cells.put(1L, new ImmutableCell<>(1, -1, "invalid"));
        SparseGrid<String> source = new SparseGrid<>(2, 2, cells);
        assertThrows(IndexOutOfBoundsException.class, () -> grid.putAll(source));
        assertEquals("existing", grid.get(0, 0));
        assertEquals(1, grid.size());

        cells.put(1L, new ImmutableCell<>(1, 0, null));
        assertThrows(IllegalArgumentException.class, () -> grid.putAll(source));
        assertEquals("existing", grid.get(0, 0));
        assertEquals(1, grid.size());
    }

    @Test
    public void test_putAll_self() {
        SparseGrid<String> grid = SparseGrid.create(2, 2);
        grid.put(0, 0, "first");
        grid.put(1, 1, "second");
        grid.putAll(grid);
        assertEquals(2, grid.size());
        assertEquals("first", grid.get(0, 0));
        assertEquals("second", grid.get(1, 1));
    }

    @Test
    public void test_equals_sparseUsesOrderedIteration() {
        int[] comparisons = {0};
        Comparator<Long> comparator = (first, second) -> {
            comparisons[0]++;
            return first.compareTo(second);
        };
        SortedMap<Long, Cell<String>> firstCells = new TreeMap<>(comparator);
        SortedMap<Long, Cell<String>> secondCells = new TreeMap<>(comparator);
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
        assertFalse(grid.cells().removeAll(List.of(first)));
        assertThrows(NullPointerException.class, () -> grid.cells().removeAll(null));
    }

    @Test
    public void test_cells_retainAll_liveViewsAndReusedCells() {
        SparseGrid<String> grid = SparseGrid.create(1, 4);
        for (int i = 0; i < 4; i++) {
            grid.put(0, i, "value" + i);
        }
        Collection<Cell<String>> source = reusingCells(List.of(
                ImmutableCell.of(0, 1, "value1"), ImmutableCell.of(0, 2, "value2")));
        assertTrue(grid.cells().retainAll(source));
        assertFalse(grid.contains(0, 0));
        assertEquals("value1", grid.get(0, 1));
        assertEquals("value2", grid.get(0, 2));
        assertFalse(grid.contains(0, 3));

        grid.put(0, 3, "value3");
        SortedSet<Cell<String>> tail = grid.cells().tailSet(ImmutableCell.of(0, 2, "bound"));
        assertTrue(grid.cells().retainAll(tail));
        assertFalse(grid.contains(0, 1));
        assertEquals("value2", grid.get(0, 2));
        assertEquals("value3", grid.get(0, 3));
        assertFalse(tail.retainAll(tail));
        assertTrue(tail.retainAll(Collections.emptyList()));
        assertTrue(grid.isEmpty());
        assertThrows(NullPointerException.class, () -> grid.cells().retainAll(null));
    }

    @Test
    public void test_cells_removeAll_smallCollection() {
        int[] visited = {0};
        SortedMap<Long, Cell<String>> backing = new TreeMap<>();
        for (int i = 0; i < 100; i++) {
            backing.put(Integer.toUnsignedLong(i ^ Integer.MIN_VALUE), ImmutableCell.of(0, i, "value" + i));
        }
        SortedMap<Long, Cell<String>> tracked = new ForwardingSortedMap<>() {
            @Override
            protected SortedMap<Long, Cell<String>> delegate() {
                return backing;
            }
            @Override
            public Collection<Cell<String>> values() {
                return new ForwardingCollection<>() {
                    @Override
                    protected Collection<Cell<String>> delegate() {
                        return backing.values();
                    }
                    @Override
                    public Iterator<Cell<String>> iterator() {
                        Iterator<Cell<String>> iterator = backing.values().iterator();
                        return new Iterator<>() {
                            @Override
                            public boolean hasNext() {
                                return iterator.hasNext();
                            }
                            @Override
                            public Cell<String> next() {
                                visited[0]++;
                                return iterator.next();
                            }
                            @Override
                            public void remove() {
                                iterator.remove();
                            }
                        };
                    }
                };
            }
        };
        SparseGrid<String> grid = new SparseGrid<>(1, 100, tracked);
        assertFalse(grid.cells().removeAll(Collections.emptyList()));
        assertEquals(0, visited[0]);
        assertTrue(grid.cells().removeAll(List.of(ImmutableCell.of(0, 40, "value40"))));
        assertTrue(visited[0] <= 1);
        assertFalse(grid.contains(0, 40));
        assertFalse(grid.cells().removeAll(List.of(ImmutableCell.of(0, 41, "wrong"))));
        assertEquals("value41", grid.get(0, 41));
        assertTrue(grid.cells().removeAll(Arrays.asList(
                null, "not a cell", new MockCell(-1, 0, "invalid"), ImmutableCell.of(0, 42, "value42"))));
        assertFalse(grid.contains(0, 42));
    }

    @Test
    public void test_cells_removeAll_liveViews() {
        SparseGrid<String> grid = SparseGrid.create(1, 8);
        for (int i = 0; i < 8; i++) {
            grid.put(0, i, "value" + i);
        }
        SortedSet<Cell<String>> head = grid.cells().headSet(ImmutableCell.of(0, 3, "bound"));
        assertTrue(grid.cells().removeAll(Collections.unmodifiableSortedSet(head)));
        assertEquals(5, grid.size());
        assertFalse(grid.contains(0, 0));
        assertFalse(grid.contains(0, 2));
        assertTrue(grid.contains(0, 3));

        SortedSet<Cell<String>> middle = grid.cells().subSet(
                ImmutableCell.of(0, 3, "bound"), ImmutableCell.of(0, 6, "bound"));
        SortedSet<Cell<String>> tail = grid.cells().tailSet(ImmutableCell.of(0, 5, "bound"));
        assertTrue(middle.removeAll(tail));
        assertFalse(grid.contains(0, 5));
        assertTrue(grid.contains(0, 3));
        assertTrue(grid.contains(0, 6));
        assertTrue(middle.removeAll(middle));
        assertEquals(2, grid.size());
        assertTrue(grid.cells().removeAll(grid.cells()));
        assertTrue(grid.isEmpty());
    }

    @Test
    public void test_cells_removeAll_largerCollection() {
        SparseGrid<String> grid = SparseGrid.create(2, 2);
        grid.put(0, 0, "first");
        grid.put(0, 1, "second");
        Set<Cell<String>> removal = Set.of(
                ImmutableCell.of(0, 0, "wrong"),
                ImmutableCell.of(0, 1, "second"),
                ImmutableCell.of(1, 0, "absent"));
        assertTrue(grid.cells().removeAll(removal));
        assertEquals("first", grid.get(0, 0));
        assertFalse(grid.contains(0, 1));
    }

    @Test
    public void test_cells_removeAll_rangeWithSmallerLiveView() {
        SparseGrid<String> grid = SparseGrid.create(1, 8);
        for (int i = 0; i < 8; i++) {
            grid.put(0, i, "value" + i);
        }
        SortedSet<Cell<String>> range = grid.cells().subSet(
                ImmutableCell.of(0, 1, "bound"), ImmutableCell.of(0, 7, "bound"));
        SortedSet<Cell<String>> tail = grid.cells().tailSet(ImmutableCell.of(0, 6, "bound"));
        assertTrue(range.removeAll(tail));
        assertFalse(grid.contains(0, 6));
        assertTrue(grid.contains(0, 5));
        assertTrue(grid.contains(0, 7));
    }

    @Test
    public void test_cells_removeAll_reusedIteratorCell() {
        Collection<Cell<String>> source = reusingCells(List.of(
                ImmutableCell.of(0, 0, "first"), ImmutableCell.of(0, 1, "second")));
        SparseGrid<String> grid = SparseGrid.create(1, 3);
        grid.put(0, 0, "first");
        grid.put(0, 1, "second");
        grid.put(0, 2, "third");
        assertTrue(grid.cells().removeAll(source));
        assertFalse(grid.contains(0, 0));
        assertFalse(grid.contains(0, 1));
        assertEquals("third", grid.get(0, 2));

        grid.put(0, 0, "first");
        grid.put(0, 1, "second");
        grid.remove(0, 2);
        assertTrue(grid.cells().removeAll(source));
        assertTrue(grid.isEmpty());
    }

    private static Collection<Cell<String>> reusingCells(List<Cell<String>> cells) {
        return new AbstractCollection<>() {
            @Override
            public int size() {
                return cells.size();
            }
            @Override
            public Iterator<Cell<String>> iterator() {
                Iterator<Cell<String>> iterator = cells.iterator();
                MutableCell<String> reused = new MutableCell<>(0, 0, "");
                return new Iterator<>() {
                    @Override
                    public boolean hasNext() {
                        return iterator.hasNext();
                    }
                    @Override
                    public Cell<String> next() {
                        Cell<String> cell = iterator.next();
                        reused.set(cell.getRow(), cell.getColumn(), cell.getValue());
                        return reused;
                    }
                };
            }
        };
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

    @Test
    public void test_cells_rangeViews_negativeBounds() {
        SparseGrid<String> grid = SparseGrid.create(2, 2);
        grid.put(0, 1, "first");
        grid.put(1, 0, "second");
        SortedSet<Cell<String>> tail = grid.cells().tailSet(new MockCell(1, -1, "bound"));
        assertEquals(List.of(ImmutableCell.of(1, 0, "second")), new ArrayList<>(tail));
        assertEquals(2, grid.cells().tailSet(new MockCell(-1, 5, "bound")).size());
        assertEquals("first", grid.cells().first().getValue());
        assertEquals("second", grid.cells().last().getValue());
    }

    @Test
    public void test_deserialize_rejectsInvalidCells() throws Exception {
        SparseGrid<String> grid = SparseGrid.create(2, 2);
        grid.put(0, 0, "first");
        Field field = SparseGrid.class.getDeclaredField("cells");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        SortedMap<Long, Cell<String>> cells = (SortedMap<Long, Cell<String>>) field.get(grid);
        Long key = cells.firstKey();
        cells.put(key, ImmutableCell.of(0, 1, "wrong key"));
        assertThrows(InvalidObjectException.class, () -> serializeDeserialize(grid));
        cells.put(key, new MutableCell<>(0, 0, "mutable"));
        assertThrows(InvalidObjectException.class, () -> serializeDeserialize(grid));
        assertThrows(InvalidObjectException.class, () -> serializeDeserialize(
                new SparseGrid<>(2, 2, new TreeMap<>(Comparator.<Long>naturalOrder()))));
    }

    @Test
    public void test_deserialize_cyclicFromCell() throws Exception {
        SparseGrid<Object> grid = SparseGrid.create(1, 1);
        grid.put(0, 0, grid);
        Cell<Object> cell = grid.cell(0, 0);

        ImmutableCell<?> copy = (ImmutableCell<?>) serializeDeserialize(cell);
        SparseGrid<?> copyGrid = (SparseGrid<?>) copy.getValue();
        assertSame(copy, copyGrid.cell(0, 0));

        setField(grid, "rowCount", 0);
        assertThrows(InvalidObjectException.class, () -> serializeDeserialize(cell));
    }

    @Test
    public void test_deserialize_rejectsNegativeSize() throws Exception {
        byte[] bytes = serialize(SparseGrid.create(2, 2));
        // the stream ends with the four byte map size followed by an end marker
        bytes[bytes.length - 5] = (byte) 0xFF;
        assertThrows(InvalidObjectException.class, () -> deserialize(bytes));
    }

}
