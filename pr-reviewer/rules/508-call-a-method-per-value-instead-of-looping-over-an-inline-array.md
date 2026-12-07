# 508: Call a Method per Value Instead of Looping Over an Inline Array

Do not build a temporary array only to loop over it. When a `for` loop that the diff adds or changes iterates over an array literal of one or two values written in the loop header, such as `for (String foo : new String[] {"A", "B"})`, run the body once per value instead: when the body is one call, call it once per value, and when the body is more than one statement, extract it to a private method that takes the value and call that once per value. This rule covers code that is not test code; rule 609 covers tests, which are files in a `src/test` or `src/testIntegration` directory and files whose name ends in `Test.java`.

**Rationale:** An array created only so that a loop has something to iterate is a throwaway collection, and it makes the reader parse the array, the loop variable, and the body to learn that the same steps run for two named values. One call per value says that directly, and a private method names the steps once. The limit is two values because outside a test, where a run of calls does not double as a table of cases, a run of three or more identical calls no longer reads faster than the loop.

A violation is a `for` loop in code that is not test code whose iterable is a `new X[] {...}` literal with one or two elements, written directly in the loop header. Do not flag a loop over three or more values; a loop over a constant, a field, or the result of a method, since that array is not temporary; a first match search whose body returns, breaks, or continues, since separate calls cannot express the early exit; or, per rule 001, an existing loop that the diff does not touch.

**Example:** `a68f6f0c3390` looped over two external reference codes in a new site initializer to link each chatbot to its agent definition, and Brian Chan asked to call a method twice. The fix in `63a28fc9c547` extracted the body to a private method and called it once per code.

```diff
-	for (String foo : new String[] {"FOO_A", "FOO_B"}) {
-		Bar bar = _barLocalService.getBar(foo);
-		Baz baz = _bazLocalService.getBaz(foo + "_BAZ");
-
-		_qux.associate(bar, baz);
-	}
+	_associate("FOO_A");
+	_associate("FOO_B");
+}
+
+private void _associate(String foo) throws Exception {
+	Bar bar = _barLocalService.getBar(foo);
+	Baz baz = _bazLocalService.getBaz(foo + "_BAZ");
+
+	_qux.associate(bar, baz);
```