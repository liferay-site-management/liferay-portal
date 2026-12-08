# 607: Prefer Before and After Over Class Level and per Scenario Setup

Set up and tear down test state in instance methods annotated with `@Before` and `@After`, not in static methods annotated with `@BeforeClass` and `@AfterClass`. Each test then starts from a fresh fixture built for it alone.

The exception is a fixture that is expensive to build, such as a new company or a deployed bundle. There `@BeforeClass` is the right call, so the suite pays the cost once rather than per test.

Shared setup belongs in `@Before`, not in a helper that each scenario calls. The class under test and the mocks that every scenario uses are `private final` fields initialized at their declaration, and they are wired and stubbed once in the `@Before` method. A helper that each scenario calls sets only what the scenario varies, such as a stubbed return value or an entry in a backing map, and resets the shared mocks with `Mockito.clearInvocations` when several scenarios share one test method.

**Rationale:** Instance level setup gives each test its own state. Class level setup shares one static fixture across every test in the class, which couples the tests through it: when one test mutates the fixture, the others fail or pass depending on the order they run in, and nothing in the code points at the cause. Rebuilding the class under test and its mocks in a helper buries the real differences between scenarios inside setup that is the same every time.

A violation is a `@BeforeClass` or `@AfterClass` method that builds or releases a fixture cheap enough to build per test. Also a violation is a helper in a unit test that each scenario calls to construct the class under test again or to create again a mock that every scenario shares. Do not flag class level setup of a fixture that is expensive to build or a helper that sets only what the scenario varies, and per rule 001 do not flag a class that already follows the convention of its siblings.

**Example:** a static `setUpClass` that assigns a fixture to a static field should become an instance `setUp` that assigns it to an instance field. Commit `f72bb1c6e978` added `_setUpAutofixResourceImpl`, which every scenario called to construct `AutofixResourceImpl` and mock `Http` again, and `362ff1b5443f` made them final fields wired in `@Before`.

```diff
-@BeforeClass
-public static void setUpClass() throws Exception {
+@Before
+public void setUp() throws Exception {
 	_fixture = createFixture();
 }
```

```diff
-private void _setUpFoo(String bar) throws Exception {
-	_fooImpl = new FooImpl();
-	_http = Mockito.mock(Http.class);
-	...
+@Before
+public void setUp() throws Exception {
+	... (wire and stub _fooImpl and _http once)
+}
+
+private void _setUpBar(String bar) {
+	Mockito.clearInvocations(_http);
+
+	_bars.put("bar", bar);
 }

-private FooImpl _fooImpl;
-private Http _http;
+private final FooImpl _fooImpl = new FooImpl();
+private final Http _http = Mockito.mock(Http.class);
```