# 103: Name a Variable After What It Holds

Name a variable after the type or content it holds, not after an incidental role. A `JSONObject` is `jsonObject`; a `String` that holds JSON ends in `JSON`, as in `objectDefinitionJSON`; a `Page` ends in `Page`. When only one instance of a type is in scope, the plain type name is enough (`enumeration`, `file`); add a qualifier only to distinguish several instances of the same type.

A collection takes the plural and needs no type suffix on its own: `String userName` pairs with `String[] userNames`. Add an `...Array` or `...List` suffix only to break a tie, when the same content is held in two collection types in the same scope, such as a `String[]` and a `List<String>` of the same thing. Then suffix to tell them apart, as `userNamesArray` with `userNamesList`, or leave one as the plain plural and suffix the other, and stay consistent across the class. A plain plural array such as `requestBlacklistItems` is correct on its own.

A numeric suffix is a qualifier too: end a field or local in `1` only when its `2` is created or used in the same scope, the same method body or, for a test field, the same test method or the shared `@Before` method that every test runs. A method that only touches one instance names it without the digit, judged per method: a class that declares both `_foo1` and `_foo2` does not clear a test method that only ever has `_foo1`. When the diff does not show the `@Before` method, read the file. When the same class also has a method that needs two instances, name that pair by role, such as `_sourceFoo` and `_targetFoo`, rather than keeping `_foo1` and `_foo2` beside a bare `_foo`, which SourceFormatter's `VariableNameCheck` rejects. Uppercase `static final` constants are out of scope, since rule 108 numbers them.

**Rationale:** A name that states the type tells the reader what they are handling without tracing back to the declaration, and it keeps similar variables named the same way across the codebase. A name taken from an incidental role (`metadata`, `userValue`, `result`) hides the type and invites a mismatch between the name and what the value actually is. The collection suffix earns its place only when it resolves a real ambiguity, so adding `Array` to an array that has no `List` twin is the redundant noise this naming avoids. A digit tells the reader that a second instance exists and that the two are contrasted; SourceFormatter renames a bare `foo` to `foo1` when a `foo2` is in scope, but nothing checks that each method that uses a numbered name earns it.

A violation is a variable named for an incidental role rather than its type or content, or a name whose stated type does not match what it holds — a `String` of JSON named `objectDefinitionString` rather than `objectDefinitionJSON`, or a collection named as if it held a single element. A plural array without an `...Array` suffix is not a violation unless another collection of the same content shares its name. Also a violation is a field or local ending in `1` that a method uses while neither that method nor the shared `@Before` method creates or uses its `2`; do not flag a method that uses only `_foo1` when the shared `@Before` method creates both, a pair that a method creates and uses together, or an uppercase `static final` constant.

**Example:** commit `a8af2ca` renamed `metadataJSONObject` to `jsonObject`; `ec36099` renamed `objectDefinitionString` to `objectDefinitionJSON` because it holds JSON; `84d9629` renamed `getAgentDefinitions` to `getAgentDefinitionsPage` because it returns a `Page`; `320d3dc` renamed the vague `result` to `json`, the JSON that `getJSON` returns. Commit `6dcf1799aff5` had seven tests of `CTScoreMessageListenerTest` create and use only `_ctCollection1`, while `_ctCollection2` existed for the one test that moves an entry between two publications; `a88c327b6834` named the single instance `_ctCollection` and the pair `_sourceCTCollection` and `_targetCTCollection`.

```diff
 @Test
 public void testFoo() throws Exception {
-	_bar1 = _addBar();
+	_bar = _addBar();

-	_baz.doSomething(_bar1);
+	_baz.doSomething(_bar);
 }

 @Test
 public void testMoveFoo() throws Exception {
-	_bar1 = _addBar();
-	_bar2 = _addBar();
+	_sourceBar = _addBar();
+	_targetBar = _addBar();
```