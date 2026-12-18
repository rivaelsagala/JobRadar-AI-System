package com.agentai.lokerradar.match;

/** One automatic pass over unscored postings; the scheduler owns when it runs. */
public interface Pipeline {

    PipelineStats run();
}
