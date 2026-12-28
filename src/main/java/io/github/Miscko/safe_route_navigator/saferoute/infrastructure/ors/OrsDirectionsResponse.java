package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors;

import java.util.List;

record OrsDirectionsResponse(List<Feature> features) {

    record Feature(Properties properties, Geometry geometry) {
    }

    record Properties(Summary summary, List<Segment> segments) {
    }

    record Summary(Double distance, Double duration) {
    }

    record Segment(Double distance, Double duration, List<Step> steps) {
    }

    record Step(Double distance, Double duration, List<Integer> way_points) {
    }

    record Geometry(List<List<Double>> coordinates) {
    }
}
