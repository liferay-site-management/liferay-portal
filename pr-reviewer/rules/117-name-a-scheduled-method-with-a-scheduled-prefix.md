# 117: Name a Scheduled Method With a Scheduled Prefix

Name a method annotated `@Scheduled` with the prefix `scheduled` followed by the verb phrase that rule 105 asks for: `scheduledSyncJiraIssues`, not `syncJiraIssues`. The prefix applies only to the method the scheduler invokes, not to the private helpers it calls, which keep a plain verb.

**Rationale:** The prefix tells the reader, at the call site and in every log line or stack trace that carries the name, that the method runs on a timer rather than in response to a request, without opening the class to find the annotation. It is also the form most `@Scheduled` methods under `workspaces` already take, so a method without it is the odd one out.

A violation is a method annotated `@Scheduled` whose name does not start with `scheduled`. Do not flag a helper that a scheduled method calls, or a method that is scheduled some other way, such as through a `SchedulerEntry`.

**Example:** `5ddf331e0001` added a `PageSpeedScanService` whose `@Scheduled` method was named `processQueuedScans`, and Brian Chan pointed out that most such methods start with `scheduled`. The resubmission in `83671396a574` renamed it `scheduledProcessQueuedScans`.

```diff
 @Scheduled(fixedDelay = 30000)
-public void processFoos() {
+public void scheduledProcessFoos() {
```