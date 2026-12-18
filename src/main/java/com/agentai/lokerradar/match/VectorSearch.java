package com.agentai.lokerradar.match;

import java.util.List;

/** Nearest postings for a query vector, cheapest first. */
public interface VectorSearch {

    List<VectorHit> topK(float[] vector, int limit);
}
