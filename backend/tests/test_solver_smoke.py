"""P0.3 compatibility checks on synthetic inputs only."""

import time

import networkx as nx
import pytest
from ortools.sat.python import cp_model


def test_networkx_shortest_path_example():
    # https://networkx.org/documentation/stable/reference/algorithms/generated/networkx.algorithms.shortest_paths.generic.shortest_path.html
    start = time.perf_counter()
    path = nx.shortest_path(nx.path_graph(5), source=0, target=4)
    print(f"NetworkX path={path} elapsed={time.perf_counter() - start:.6f}s")
    assert path == [0, 1, 2, 3, 4]


def test_cp_sat_example():
    # https://developers.google.com/optimization/cp/cp_solver
    model = cp_model.CpModel()
    x, y, z = (model.new_int_var(0, 2, name) for name in "xyz")
    model.add(x != y)
    solver = cp_model.CpSolver()
    status = solver.solve(model)
    assert status in (cp_model.OPTIMAL, cp_model.FEASIBLE)
    values = tuple(solver.value(v) for v in (x, y, z))
    print(f"CP-SAT {solver.status_name(status)} xyz={values} wall={solver.wall_time:.6f}s")
    assert values[0] != values[1]
    assert all(0 <= value <= 2 for value in values)


@pytest.mark.parametrize(
    "budget,require_clue,expected",
    [(9, True, "ABC"), (8, True, None), (8, False, "ACB")],
)
def test_directed_walk(budget, require_clue, expected):
    graph = nx.DiGraph()
    graph.add_weighted_edges_from(
        [("A", "B", 4), ("A", "C", 2), ("B", "C", 5), ("C", "B", 3)],
        weight="minutes",
    )
    # Start at A and visit both remaining points exactly once, without returning.
    model = cp_model.CpModel()
    edges = {(u, v): model.new_bool_var(u + v) for u, v in graph.edges}
    order = {v: model.new_int_var(0, 2, v) for v in graph}
    model.add(order["A"] == 0)
    for v in ("B", "C"):
        model.add_exactly_one(edges[u, v] for u in graph.predecessors(v))
    for u in graph:
        model.add_at_most_one(edges[u, v] for v in graph.successors(u))
    for (u, v), taken in edges.items():
        model.add(order[v] == order[u] + 1).only_enforce_if(taken)
    if require_clue:
        model.add(order["B"] < order["C"])
    minutes = sum(graph[u][v]["minutes"] * taken for (u, v), taken in edges.items())
    model.add(minutes <= budget)
    model.minimize(minutes)

    solver = cp_model.CpSolver()
    status = solver.solve(model)
    print(f"budget={budget} clue={require_clue} {solver.status_name(status)} "
          f"wall={solver.wall_time:.6f}s")
    if expected is None:
        assert status == cp_model.INFEASIBLE
        return
    assert status == cp_model.OPTIMAL
    path = sorted(graph, key=lambda v: solver.value(order[v]))
    cost = nx.path_weight(graph, path, weight="minutes")
    print(f"path={'->'.join(path)} minutes={cost}")
    assert "".join(path) == expected
    assert cost == solver.value(minutes) <= budget
