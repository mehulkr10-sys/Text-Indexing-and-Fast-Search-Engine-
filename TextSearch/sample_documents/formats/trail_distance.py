"""Summarize walking distances recorded along a mountain ridge."""


def total_elevation_gain(heights):
    return sum(max(0, end - start) for start, end in zip(heights, heights[1:]))
