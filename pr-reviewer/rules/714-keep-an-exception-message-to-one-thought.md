# 714: Keep an Exception Message to One Thought

An exception message states the problem as one clause, such as `Unable to find the bar of the foo`. It does not join a second thought with a semicolon, and it does not append to that clause an instruction to the caller, such as "rescan the domain" or "contact an administrator". When the remedy is worth recording, put it in a log message.

**Rationale:** An exception message reaches callers, exception mappers, and logs that know nothing of the remedy, so it names the problem and nothing else. A remedy joined to it with a semicolon reads as a second message squeezed into the first, and it tells every caller to take a step that only an operator can take.

A violation is the message string passed to an exception constructor that contains a semicolon, or that appends an instruction to the caller to the clause that states the problem. Do not flag a log message, which may carry a remedy, or a message of two or more complete sentences, which rule 703 allows.

**Example:** `f72bb1c6e978` threw an exception whose message ended in `; rescan the domain`, and Brian Chan asked to rephrase it in the affirmative as one thought without the semicolon. The fix in `362ff1b5443f` kept only the statement of the problem.

```diff
 if (fooId == 0) {
 	throw new FooException(
-		"Unable to find the bar of the foo; rescan the baz");
+		"Unable to find the bar of the foo");
 }
```