package com.agentai.lokerradar.notify;

import com.agentai.lokerradar.ingest.JobPosting;
import com.agentai.lokerradar.match.ScoreResult;

/** Port the pipeline uses to alert; Telegram is the only implementation for now. */
public interface Notifier {

    NotifyOutcome notify(JobPosting posting, ScoreResult score);
}
