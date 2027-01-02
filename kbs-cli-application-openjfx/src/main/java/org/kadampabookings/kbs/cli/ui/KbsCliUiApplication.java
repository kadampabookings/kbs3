package org.kadampabookings.kbs.cli.ui;

import org.kadampabookings.kbs.cli.writescope.WriteSweep;
import org.kadampabookings.kbs.cli.writescope.RollbackProof;
import org.kadampabookings.kbs.cli.writescope.WriteProbe;
import org.kadampabookings.kbs.cli.writescope.WriteProbeFactory;
import org.kadampabookings.kbs.cli.writescope.WriteSweepRunner;
import org.kadampabookings.kbs.cli.writescope.CallerOwnPerson;
import org.kadampabookings.kbs.cli.writescope.WriteShapes;
import org.kadampabookings.kbs.cli.writescope.WriteVerdict;
import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.CallerSession;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.query.cli.DelimitedText;
import dev.webfx.stack.db.query.cli.DqlColouring;
import dev.webfx.stack.db.query.cli.DqlComments;
import dev.webfx.stack.db.query.cli.SlotNames;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlResult;
import dev.webfx.stack.db.query.cli.DqlRunner;
import dev.webfx.stack.db.query.cli.DqlSubmitRunner;
import dev.webfx.stack.db.query.cli.QueryParameters;
import dev.webfx.stack.db.query.cli.ResultOrigin;
import dev.webfx.stack.db.query.cli.ResultRules;
import dev.webfx.stack.db.query.cli.Scratchpad;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.ServerHistory;
import dev.webfx.stack.db.query.cli.StatementBlocks;
import dev.webfx.stack.db.query.cli.WindowLayout;
import dev.webfx.stack.db.query.cli.SessionCache;
import dev.webfx.stack.db.query.cli.StatementShape;
import dev.webfx.stack.db.query.cli.WriteBatch;
import dev.webfx.stack.db.query.cli.WritePreview;
import dev.webfx.stack.db.query.cli.DomainModelDescription;
import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainField;
import org.kadampabookings.kbs.cli.analyze.DqlAnalyze;
import dev.webfx.stack.db.query.cli.BusCallRunner;
import org.kadampabookings.kbs.cli.readscope.ColumnRules;
import org.kadampabookings.kbs.cli.readscope.CallCommand;
import org.kadampabookings.kbs.cli.readscope.HttpRouteDiff;
import org.kadampabookings.kbs.cli.readscope.HttpRoutes;
import org.kadampabookings.kbs.cli.readscope.Endpoints;
import org.kadampabookings.kbs.cli.readscope.EntryGuardReport;
import org.kadampabookings.kbs.cli.writescope.WriteColumnRules;
import org.kadampabookings.kbs.cli.readscope.Invariant;
import org.kadampabookings.kbs.cli.readscope.Probe;
import org.kadampabookings.kbs.cli.readscope.Probes;
import org.kadampabookings.kbs.cli.readscope.Scenario;
import org.kadampabookings.kbs.cli.readscope.ScenarioRunner;
import org.kadampabookings.kbs.cli.readscope.Scenarios;
import org.kadampabookings.kbs.cli.readscope.EntitySweep;
import org.kadampabookings.kbs.cli.readscope.FieldCensus;
import org.kadampabookings.kbs.cli.readscope.FieldSweep;
import org.kadampabookings.kbs.cli.readscope.FieldSweepRunner;
import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;
import org.kadampabookings.kbs.cli.config.KbsDataSource;
import org.kadampabookings.kbs.cli.config.ServerEnvironment;
import org.kadampabookings.kbs.cli.config.StatementHistory;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.PauseTransition;
import javafx.animation.RotateTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.Button;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableCell;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.TreeTableView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The same tool with a window: a statement, a result, and — above both — who is asking.
 *
 * <h3>What this is for</h3>
 *
 * <p>It exists to replace DBeaver for the reading a developer does, so that remote database access can be
 * closed: staging first, production once the tool has earned it. That is a higher bar than a demonstration
 * — it has to be good enough that people stop reaching for the other thing — and it is why the window is
 * organised around the CALLER rather than around the result. Reading rows is what DBeaver already does
 * better; reading them AS somebody, through the application's own rules, is what it cannot do at all.
 *
 * <h3>One process, sharing the libraries rather than talking to the terminal</h3>
 *
 * <p>This is a second executable on the same shared modules, not a front end driving {@code scripts/kbs}.
 * Parsing that tool's output would mean parsing prose — it is written to be read by a person — and driving
 * it over a pipe would mean an RPC protocol to reach a client that is already a bus client. Here the bus
 * connection, the client session state and the domain model are this process's own, exactly as they are
 * the terminal's.
 *
 * <p>The session cache is shared with the terminal, deliberately: sign in at a prompt, see the slot here.
 * That sharing is also what made the cache's lack of locking worth fixing before this module existed.
 *
 * <h3>What v1 does, and what it does not</h3>
 *
 * <p>Runs a statement as the chosen slot and shows the table a UI client would draw — the select clause's
 * own columns, through {@link DqlEntityTable}, with the raw result set as the fallback for anything that
 * is not entity-shaped. Beside it, the domain model this process already holds. No export yet (which needs
 * deciding rather than adding).
 *
 * <p><b>"No writes, ever: sessions here are read-only by construction" is what this said until
 * 2026-12-09, and it was wrong in a way worth recording.</b> Read-only is a SERVER rule about ONE of the
 * two sign-ins this window offers: a device-login principal is registered as restricted and every write
 * it attempts fails with {@code [ReadOnlySessionError]}; a password principal is not restricted and never
 * was. So the sentence described a property of some sessions as though it were a property of the tool,
 * and the tool was built around it. Writes are being added — see
 * {@code docs/security/cli-writes-design.md} for why, for the three layers the server judges them with,
 * and for the one rule the client half holds to: what it works out about a statement is for the operator,
 * never for the server.
 *
 * @author Claude Code
 */
public final class KbsCliUiApplication extends Application {

    /**
     * How long a statement may take, in milliseconds.
     *
     * <p>A mutable static rather than the constant it was, because it is now the operator's to set and is
     * read from background threads as well as the FX one. Static because every caller already used it
     * that way, and there is exactly one window per process — the bus is a process-wide singleton, which
     * is the same reason this tool pins itself to one server.
     */
    private static volatile long timeoutMillis =
        WindowLayout.DEFAULT_TIMEOUT_SECONDS * 1000L;

    /**
     * Which identity THIS WINDOW asks as. Volatile because {@link #execute} reads it on a query thread.
     *
     * <p>Window-local on purpose: choosing here does NOT call {@code makeCurrent}, so the terminal sharing
     * this cache goes on using whatever slot it was using. Two identities at once is the point — a question
     * answered as an administrator and as a guest, side by side, is how you find out that a rule binds.
     * Writing the shared current slot from here would mean a window quietly changing what the next terminal
     * command does, which is the kind of action-at-a-distance this tool exists to remove, not add.
     *
     * <p>Null means "whatever the terminal's current slot is", which is also where the window starts.
     */
    private volatile String selectedSlot;

    /** Whether the next statement is asked with NO session at all. Volatile for the query thread. */
    private volatile boolean anonymousCaller;

    /**
     * The band around the pad, carrying the colour of the server a statement would be sent to.
     *
     * <p>A container rather than a border on the editor, for the reason given where it is built: a
     * tight saturated frame on a text input reads as "invalid input", which is a meaning this window
     * already spends red on.
     */
    private StackPane serverBand;

    /** The pad itself -- caller row, editor, buttons -- which takes the wash of the server's kind. */
    private VBox serverPanel;

    /**
     * What has been run, kept on disk.
     *
     * <p>It holds the values bound to those statements, which are real people's ids and emails --
     * see {@link StatementHistory} for the decision that put them there and what pays for it.
     */
    private final StatementHistory statementHistory = new StatementHistory(Path.of("conf"));

    /**
     * The statements kept on purpose, in a file of their own.
     *
     * <p>A separate file rather than a flag on a history row, because the two have opposite
     * lifetimes: the history forgets at a cap and is cleared wholesale, and a favourite has to
     * survive both or it is not kept at all. It is the same class over the same format -- a second
     * implementation of a file holding people's ids would be a second chance to get owner-only
     * permissions, atomic publishing and the version guard wrong.
     */
    private final StatementHistory savedStatements =
        new StatementHistory(Path.of("conf"), "saved-statements.tsv");

    private final ListView<StatementHistory.Entry> historyList = new ListView<>();
    private final ListView<StatementHistory.Entry> savedList = new ListView<>();

    private final Label historyNote = new Label();
    private final Label savedNote = new Label();
    private final TextField historyFilter = new TextField();
    private final TextField savedFilter = new TextField();
    private final ToggleButton historyReads = new ToggleButton("Reads");
    private final ToggleButton historyWrites = new ToggleButton("Writes");
    private final ToggleButton savedReads = new ToggleButton("Reads");
    private final ToggleButton savedWrites = new ToggleButton("Writes");
    private Rows historyRows;
    private Rows savedRows;

    /**
     * What the Favourites hold, as {@link StatementHistory.Entry#askKey} keys.
     *
     * <p>So a History row can draw its star without reading a file. updateItem runs on every scroll
     * tick, and a load() per row per tick would make the panel's smoothness depend on how many
     * statements somebody had kept.
     */
    private final java.util.Set<String> savedKeys = new java.util.HashSet<>();

    /**
     * Which statements this panel calls reads, memoised by their text.
     *
     * <p>Parsed, not matched by keyword — {@link StatementShape} runs the server's own compiler. Kept
     * because the filter re-reads the whole list on every keystroke, and a thousand parses per
     * character typed is a different panel from the one this is meant to be. The text is the key
     * because the text is all the verb depends on.
     */
    private final java.util.Map<String, Boolean> historyReadness = new java.util.HashMap<>();

    private final ListView<StatementHistory.Entry> classHistoryList = new ListView<>();
    private final ListView<StatementHistory.Entry> classSavedList = new ListView<>();
    private final Label classHistoryNote = new Label();
    private final Label classSavedNote = new Label();
    private Rows classHistoryRows, classSavedRows;
    private javafx.scene.control.Tab classSavedTab, classHistoryTab;
    private javafx.scene.Node classSavedPanel, classHistoryPanel;
    private javafx.scene.Node historyPanel;
    private javafx.scene.Node savedPanel;

    /**
     * The server tabs over each of the two statement lists.
     *
     * <p>BY ENVIRONMENT, not by server string. A tab per URL would make one per typo and one per
     * one-off host, and -- because {@link ServerEnvironment} calls everything it does not recognise
     * PRODUCTION on purpose -- it would scatter production rows across several tabs, which is the
     * opposite of setting them apart. Environment is also the distinction the window already draws
     * by the server box, so these tabs repeat a line operators read rather than inventing a second.
     */
    private final javafx.scene.control.TabPane historyServerTabs = new javafx.scene.control.TabPane();
    private final javafx.scene.control.TabPane savedServerTabs = new javafx.scene.control.TabPane();

    /** True while {@link #syncServerTabs} is rebuilding, so its own selection does not re-enter it. */
    private boolean syncingServerTabs;

    /**
     * Says which KIND of server everything here would be sent to -- the word beside the server box.
     *
     * <p>A field rather than a local because the word changes: it is the part of the server mark that
     * does not depend on seeing a colour, so it is the part that has to be kept current.
     */
    private Label serverLabel;

    private final DqlEditor statementBox = new DqlEditor(KbsDataSource.ID,
        "select name,country.name from Organization order by name limit 20");

    /**
     * The selected probe's statement, shown before anything is done with it.
     *
     * <p>The same control as the pad, read-only — not a Label, and not a TextArea. What a probe asks IS
     * DQL, and the class and field names in it are the thing being judged: whether it reads
     * {@code Conversation} or {@code ChatMessage}, whether the scope hangs off {@code event} or
     * {@code conversation.event}. Those are exactly what the decorator colours, so a preview in plain
     * text would be the one place in this window where a statement is shown without the colours that
     * make it legible — and the operator's next move, "put it in the editor", is how they would have
     * had to see it.
     *
     * <p>A field beside the pad rather than a local inside the panel, because the font-size spinner and
     * the theme flip both have to reach it: a preview left in last week's palette after a flip is the
     * kind of thing nobody reports and everybody squints at. Declared here so neither can run before it
     * exists.
     */
    private final DqlEditor probePreview = new DqlEditor(KbsDataSource.ID, "");
    private final ComboBox<Caller> slotPicker = new ComboBox<>();
    private final Button signOut = new Button("Sign out");

    /**
     * Somebody this window can ask as: a cached slot, or the visitor with no session at all.
     *
     * <p>Anonymous is in the picker rather than in the sign-in dialog because it is not a sign-in — there
     * is nothing to mint and nothing to cache. It is here because what a signed-out visitor can read is a
     * question worth asking on purpose: the point is to see a refusal or an empty answer where personal
     * data would be, and that is a check somebody should be able to run without leaving this window.
     *
     * <p>Signing in is an ENTRY here rather than a button beside it. The picker already answers "who is
     * asking"; adding a caller is the same question, and the row had run out of width for a third control.
     *
     * <p>A slot caller may be LIVE or only REMEMBERED. The cached slot is carried whole rather than its
     * entry, because a remembered slot has no entry and still has to be drawn, named and have its server
     * read: {@code slot.identity()} answers all three whichever it is, while {@code slot.entry()} is the
     * one thing that is null when there is no session left to present.
     *
     * @param slot null for anything that is not a cached slot
     */
    private record Caller(String name, SessionCache.Slot slot, boolean current, Kind kind) {
        boolean anonymous() {
            return kind == Kind.ANONYMOUS;
        }

        /** Whether picking this would ask as somebody, as against offering to sign in as them. */
        boolean live() {
            return slot != null && slot.live();
        }

        /** Who the slot is, live or not. Null for anonymous and for the sign-in row. */
        SessionCache.Identity identity() {
            return slot == null ? null : slot.identity();
        }
    }

    /** A slot, the visitor with no session, or the row that opens the sign-in dialog. */
    private enum Kind { SLOT, ANONYMOUS, SIGN_IN }

    private static final Caller ANONYMOUS = new Caller("anonymous", null, false, Kind.ANONYMOUS);
    private static final Caller SIGN_IN = new Caller("sign in", null, false, Kind.SIGN_IN);

    /** What was selected before, so choosing "Sign in…" can put it back rather than becoming a caller. */
    private Caller previousCaller = ANONYMOUS;

    /** Kept for the sign-in dialog, which needs an owner. */
    private Stage stage;

    /** Folds the model browser away. Its arrow says which way it would move the edge. */
    /**
     * The Domain tool in the vertical bar on the left — one button today, a column of them tomorrow.
     *
     * <p>A {@link ToggleButton} because that is the question it answers: which view is in the panel, not
     * "do a thing". With one tool it reads as a switch, and when there are several it will read as a
     * choice without the handling changing shape.
     */
    private final ToggleButton domainTool = new ToggleButton();

    /** The Settings tool, beside Domain. */
    private final ToggleButton settingsTool = new ToggleButton();

    /** The read-scope tool: the probe catalogue, and the scenarios that run groups of it. */
    private final ToggleButton probesTool = new ToggleButton();

    /** The fourth view: the sweep, its diff and the census behind both. */
    private final ToggleButton sweepTool = new ToggleButton();
    /** The rail's Endpoints tool: the calls this tool may make that are not statements. */
    private final ToggleButton endpointsTool = new ToggleButton();
    private final ToggleButton routesTool = new ToggleButton();

    /** The History tool: what has been run, by whom, against which server. */
    private final ToggleButton historyTool = new ToggleButton();
    private final ToggleButton savedTool = new ToggleButton();

    /**
     * The hairlines that cut the rail into its three groups.
     *
     * <p>Held rather than made and forgotten, because they are painted in {@link Theme#hairline()} like
     * every other rule in this window and have to be repainted when the theme flips -- a divider left at
     * the light shade is invisible on the dark background, which looks like no grouping at all.
     */
    private final List<javafx.scene.layout.Region> railDividers = new ArrayList<>();

    /** The write panel's own controls. The census is not here yet; the shapes are. */
    /**
     * Read and write scope, in one view with a tab each.
     *
     * <p>They were two tools on the rail, which said they were two kinds of thing. They are one kind
     * asked twice -- curated cases, each carrying the same {@code Coverage} and each judged against a
     * declared expectation -- and the rail said so by putting a flask next to a magnifying glass.
     *
     * <p>The remembered panel name doubles as the remembered tab: a layout saved as "write" opens this
     * view on the Write tab, so nothing had to be added to the saved layout and nothing saved by an
     * older build opens on the wrong thing.
     */
    private javafx.scene.control.TabPane scopeTabs;

    /**
     * The two sweeps, in one view with a tab each — the same arrangement as {@link #scopeTabs} and for
     * the same reason: one question asked of reads and of writes.
     *
     * <p>The write half did not exist in this window until 2026-12-11. Everything it does was in the
     * command line's {@code write-sweep}, where it was reachable only by someone who already knew the
     * flags, and the rollback demonstration that licenses it now runs from shared code rather than
     * from a copy living next to the command.
     */
    private javafx.scene.control.TabPane sweepTabs;
    private final ComboBox<String> writeCaller = new ComboBox<>();
    private final TextField writeOtherPerson = new TextField();
    private final TextField writeOtherAttendance = new TextField();
    private final TextField writeOtherConversation = new TextField();
    private final Button writeRunShapes = new Button();
    private final Label writeRefusal = new Label();
    private Label writeNote;
    private String writeIdsLoadedFor;
    private final Label writeProgress = new Label();
    private final ListView<String> writeResults = new ListView<>();

    // The write sweep's own controls. It shares the shapes' caller machinery and nothing else: the
    // shapes ask ten named questions, this asks every class in the model the same one.
    private final ComboBox<String> writeSweepCaller = new ComboBox<>();
    private final Button writeSweepRun = new Button();
    private final Label writeSweepPlan = new Label();
    private final Label writeSweepRefusal = new Label();
    private final Label writeSweepProgress = new Label();
    private final javafx.scene.control.ProgressBar writeSweepBar =
        new javafx.scene.control.ProgressBar(0);
    private final ListView<String> writeSweepResults = new ListView<>();

    /** The panel's own way out, in its top bar. The tool button is how it comes back. */
    private final Button hideBrowser = new Button();

    /** What the panel is showing, by the tool's name — {@code "domain"} or {@code "settings"}. */
    private String openPanel = WindowLayout.DEFAULT_PANEL;

    /** What the Domain panel calls itself once the model is loaded and the classes counted. */
    private String domainTitle = "Domain";
    /** The class filter's two inputs and the full list, so a repaint elsewhere can re-apply them. */
    private TextField classFilter;
    private javafx.scene.control.CheckBox onlyReadable;
    private List<DomainClass> allClasses = List.of();

    /** The panel's header, which names whichever tool is open. */
    private final Label panelTitle = new Label();

    /** The one pane the tools swap content inside, so the SplitPane's item never changes. */
    private final BorderPane panelHolder = new BorderPane();

    /** The two views, built once each and swapped in and out of the holder. */
    private javafx.scene.Node domainPanel, settingsPanel, probesPanel, sweepPanel, writePanel,
                              writeSweepPanel, endpointsPanel, routesPanel;
    private TableView<HttpRoutes.Route> routeList;
    private TextField routeFilter;
    private final CheckBox routesOpenOnly = new CheckBox("Open writes only");
    private Label routesCount;
    private VBox routeDetail;
    private SplitPane routesSplit;
    /**
     * The catalogue as it was when the panel was last opened, and where it was read from.
     *
     * <p>RE-READ ON EVERY OPEN rather than held from boot: the file is a document in the checkout,
     * edited by hand and, as this is written, being rewritten -- ten routes are moving onto the bus or
     * behind minted tickets. A window that had read it once at startup would show yesterday's surface
     * with no way to tell.
     */
    private List<HttpRoutes.Route> routes = List.of();
    private String routesProblem;

    /** Asks a running server what it actually registers, and compares that with the rows above. */
    private Button routesCompare;
    /** What the last comparison said, or why there is none to show. Never empty. */
    private Label routesDiff;
    /** One comparison at a time, as the door's own flag does the same job beside it. */
    private boolean routesComparing;
    /**
     * The last comparison's findings, by the name the route goes by, so the table can mark the rows a
     * server disagrees about.
     *
     * <p>IT CANNOT MARK THEM ALL, and that is the point of the text beside it. A route the server
     * registers and the catalogue never mentions has NO ROW HERE to colour -- it is precisely the row
     * that does not exist. Marking what can be marked and leaving the rest to a quiet label would hide
     * the one finding worth the button.
     */
    private java.util.Map<String, HttpRouteDiff.Finding> routeDiffByName = java.util.Map.of();

    /** The Endpoints panel's parts: the catalogue, who a run would go out as, and what it found. */
    private TableView<Endpoints.Declared> endpointList;
    /** The box above the table: a word from any column of a row finds it. */
    private TextField endpointFilter;
    private final javafx.scene.control.CheckBox endpointsAll = new javafx.scene.control.CheckBox();
    private Label endpointsCount;
    private ListView<String[]> endpointChecks;
    private Label endpointsCaller, endpointsProgress, endpointsNote;
    /** The drill-down's first tab, rebuilt per selection, and what it says when there is none. */
    private VBox endpointDetail;
    private Label endpointDetailPlaceholder;
    /** The table above its drill-down, kept so a check can ask what it is made of. */
    private SplitPane endpointsSplit;
    private final Button endpointsRun = new Button("Run checks");
    private final Button endpointsCall = new Button("Call…");
    private final Button endpointsAsk = new Button("Ask the door");
    /** The summary of the last door answer, laid out by {@link EntryGuardReport#lines()}. */
    private Label endpointsDoor;
    private boolean doorRunning;
    /**
     * The last answer and the caller it was obtained as, or nulls.
     *
     * <p>THE TWO ARE ONE FACT. A verdict is only ever about a caller, and the column below draws it
     * beside a declared audience that never changes -- so an answer kept after the picker moved would
     * read as this caller's. {@link #forgetDoorAnswer} drops both wherever the picker is touched.
     */
    private EntryGuardReport doorReport;
    private String doorReportCaller;
    private java.util.Map<String, EntryGuardReport.Row> doorByAddress = java.util.Map.of();

    /** Read once, written at several different moments — see {@link WindowLayout#saveDarkMode}. */
    private final WindowLayout layout = new WindowLayout(Path.of("conf"));

    /** The chrome whose colours are decided in Java and so must be re-applied when the theme flips. */
    private HBox resultBar, toolBar;
    private Label caveat, settingsNote, anonymousRowsState, rememberedState;

    /**
     * Where the caret is, under the editor, in the editor's numbering and the statement's.
     *
     * <p>Here because of what a DQL refusal says. The window sends ONE statement, so a parser answering
     * "Error in line 3, column 9" is counting inside that block — and read against the editor's own line
     * numbers it names a line with nothing wrong on it. The readout is the bridge: it says both, and
     * says the second only when the two differ. {@link StatementBlocks#caretDescription} does the
     * counting, where it can be checked.
     */
    private final Label caretPosition = new Label();

    /** Where the divider was when the browser was last folded away, so it comes back the same width. */
    private double browserWidth = WindowLayout.DEFAULT_WIDTH;

    /** Waits for typing to stop before writing the pad down. */
    private final PauseTransition saveSoon = new PauseTransition(Duration.seconds(2));

    /**
     * The server this window talks to — the one control everything else reads.
     *
     * <h3>Why it is here and not in the sign-in dialog</h3>
     *
     * <p>It was asked for three times in three ways: typed into the dialog to sign in, inherited from
     * whichever slot was last picked, and prompted for when the anonymous caller had nowhere to go. Three
     * routes to one fact, and the third existed only because the first two could not answer it. A process
     * talks to ONE server; that is a property of the window, so it belongs in the window's header where it
     * can be seen, changed, and — once the bus is connected — visibly locked.
     *
     * <p>Editable, with what has worked before on the list: {@link ServerHistory} remembers a server when
     * it answers, so the common two or three are a click and a new one is still typed once.
     */
    private final ComboBox<String> serverBox = new ComboBox<>();

    /**
     * Whether rows from an anonymous read may be shown, decided once per window.
     *
     * <p>The terminal makes this {@code --confirm-personal-data} and calls it a speed bump rather than a
     * prohibition. The reasoning carries over exactly: with no session there is no caller to attribute the
     * read to, and what a signed-out caller can reach is BY DEFINITION exposed — so those rows are the
     * likeliest of any in this tool to hold somebody's details, and the count is usually the finding.
     */
    private final BooleanProperty anonymousRowsAllowed = new SimpleBooleanProperty();
    /** The app's own name, which the title carries after whoever is signed in. */
    /**
     * What this window is called. NOT "CLI", which is the terminal binary beside it ({@code KbsCli}) and
     * would collide with the one surface here that genuinely is a command line; and no longer
     * "read-scope client", which named one panel of several after the DQL editor, the route table, the
     * endpoint catalogue and the door probe moved in. Renamed 2026-12-16.
     */
    private static final String WINDOW_TITLE = "KBS3 workbench";

    /**
     * Who the window is asking as, and against which server.
     *
     * <p>A property and not a Label, because this no longer goes in the header. It was the widest thing
     * in the caller row and the first to be ellipsised, so the one piece of text saying WHO a statement
     * would run as was routinely cut off mid-host. The title bar is as wide as the window and already
     * exists to say what a window is looking at.
     */
    private final SimpleStringProperty callerText = new SimpleStringProperty();
    /**
     * What every message that reports a problem starts with. The status line has spelled its failures
     * this way since it existed; naming it here is what lets {@link #isProblem} colour them without a
     * second flag to keep in step with the text.
     */
    private static final String PROBLEM_MARK = "\u2716";

    /**
     * What a run that held is marked with, and the twin of {@link #PROBLEM_MARK}.
     *
     * <p>A bar that is only ever marked when something is WRONG teaches people to read the absence of
     * red as success — and the absence of red is also what a run that measured nothing looks like. So
     * success says so in its own right.
     */
    private static final String SUCCESS_MARK = "\u2713";

    /**
     * A verdict nobody could reach — information, not a warning.
     *
     * <p>Most often it is the BASELINE's own row: it cannot compare itself against a baseline because
     * it is one. The caller column says so, so the mark explains itself instead of having to be worked
     * out from the detail.
     */
    private static final String UNJUDGED_MARK = "?";

    /**
     * The back office's own error text colour ({@code --color-error-700}, the {@code text-error-700} that
     * /monitor renders its failures in), so a refusal looks the same in both tools. Measured at 5.9:1
     * against the bar's background, comfortably past WCAG AA for body text -- which the lighter
     * {@code error-600} would also pass, but this is the one the back office uses for text.
     */
    private static final String PROBLEM_COLOUR = "#b91c1c";

    private final Label status = new Label();

    /**
     * The writes of an open {@code begin}…{@code commit}, held on THIS side until the commit sends them.
     *
     * <p>Touched only on the FX thread — {@link #askOnFxThread} is how the worker reaches it — because
     * it is read by the bar, written by a confirmation and committed by a run, and a buffer that three
     * threads disagree about is a transaction nobody can say the contents of.
     */
    private final WriteBatch writeBatch = new WriteBatch();

    /**
     * Says what an open transaction is holding, beside Run.
     *
     * <p>Beside RUN and not in the result bar, because it is not about any result: it changes what
     * pressing Run does. A write run with this showing is buffered rather than sent, and the one thing
     * the window must never do is let that be discovered at commit time.
     */
    private final Label transactionLabel = new Label();

    /**
     * The arc that turns beside the status line while something is in flight.
     *
     * <p>ONE node, held and re-used, because a JavaFX node has a single parent and the animation is
     * attached to the instance: building a fresh one per run would leave a transition pointing at a
     * node nothing shows any more.
     *
     * <p>It is the LABEL's graphic rather than a node of its own in the bar. The bar lays its items out
     * with eight pixels between them, so a separate spinner would float a word away from the sentence it
     * qualifies, and it would have to be unmanaged as well as hidden or it would hold that gap open all
     * day. As a graphic it sits inside the label, moves with it, and disappears completely.
     */
    private final javafx.scene.Node statusSpinner = Icons.spinner(13);

    /**
     * What turns it, owned here rather than inside {@link Icons} so that it runs only while a run does.
     *
     * <p>A second of linear rotation, repeating. LINEAR and not the default EASE_BOTH: an eased spinner
     * slows to a stop at the top of every turn, which reads as a program hesitating rather than working
     * — the opposite of what it is there to say. FROM and TO angles rather than {@code byAngle}, so the
     * node's rotation is a known value at every moment, including the one a check reads.
     */
    private final RotateTransition statusSpin = new RotateTransition(Duration.seconds(1), statusSpinner);

    /**
     * An operation with no result tab of its own — a sign-out is the only one today.
     *
     * <p>Separate from {@link ResultView#running} because it is true of the WINDOW: the bar says
     * "Signing out…" over whatever tab happens to be in front, and that tab's own run finished long ago.
     * Without this the one operation that takes a visible moment and writes to the bar directly would be
     * the one operation with no spinner.
     */
    private boolean windowOperationRunning;

    private final Button run = new Button("Run");
    private final Button copy = new Button("Copy");

    /**
     * Asks this tab's own statement again, rather than whatever the editor now holds.
     *
     * <p>Beside Copy and not beside Run, and the existing rule decides it: Run and Analyze act on the
     * EDITOR's statement, so they live under the editor; Copy and the status line are about what came
     * back, so they live under the result. This acts on the result's own statement, so here.
     *
     * <p>It repeats EXACTLY — statement, bound values and session — which is why it can be refused: a
     * repeat that quietly substituted today's values or today's caller would be a new question wearing
     * the old one's label, and telling those apart is the entire job of this window.
     */
    private final Button rerun = new Button("Rerun");

    /**
     * The two things Settings can tell a repeat to do differently, held HERE and not read from
     * {@link #layout} where they are wanted.
     *
     * <p>{@link #syncRerun} consults the second on every call, and it is called from Run's disabled
     * state — which changes on every keystroke in the server box. Reading the preferences file there
     * would open it under a cross-process lock per keystroke, which is the same trap
     * {@link ResultView#originLive} exists to avoid. They change in one place, so they are cached in
     * one place.
     */
    private boolean rerunOpensNewTab, rerunUsesCurrentSession;

    /**
     * Pins the result in front, so the next Run opens a tab beside it instead of overwriting it.
     *
     * <p>A toggle on the RESULT and not an option in Settings, and not a second Run button either. The
     * decision belongs to the moment you have an answer in front of you: running as one caller and then
     * realising it is worth comparing is the ordinary way this goes, and a preference set weeks earlier
     * or a button pressed before the first result both ask for foresight nobody has. It is also the one
     * shape that leaves the tool exactly as it was when nobody touches it — one tab, no clutter.
     *
     * <p><b>"Pin" and not "Keep"</b>, which is what it said first. It is the word this audience already
     * owns — DBeaver pins result tabs, IntelliJ pins editor tabs — and this tool exists to replace the
     * first of those. The state is called {@code pinned} everywhere in the code, so only the label was
     * out of step. And once the glyph beside it is a pin, a label reading "Keep" is two metaphors on one
     * control: the reader has to learn that the word and the picture mean the same thing.
     */
    private final ToggleButton pin = new ToggleButton("Pin");

    /**
     * Shows the statement each result came from, above the result.
     *
     * <p>The editor is a scratchpad and is expected to move on — that is what it is for. So once more
     * than one answer can be on screen, nothing on a tab says what was asked to get it: the editor holds
     * whatever is being written NOW, and the tab holds rows from whatever was written THEN. The tooltip
     * knew, which is to say nobody did.
     *
     * <p>Window-wide rather than per tab, and remembered. Comparing two callers means reading both
     * statements, and a per-tab toggle would have to be flipped on each — while the one question this
     * answers is either interesting today or it is not.
     */
    private final ToggleButton showStatement = new ToggleButton("Statement");

    /** Which shape an answer is being drawn in. */
    private enum ResultShape { TREE, TABLE }

    /**
     * One answer, three shapes: the graph, the table a client draws from the rows, and the columns the
     * server actually sent.
     *
     * <p>TWO TOGGLES BECAME THREE SEGMENTS, because two toggles could not name the third state. Tree
     * and Raw were independent switches over a mode that is not independent — an answer is drawn as
     * exactly one of these at a time — so the pair said so by going dead: Raw disabled itself whenever
     * the tree was up, there being no grid underneath for it to re-read. That left "the table a client
     * draws", the ordinary state this window spends its life in, as the thing you reached by switching
     * Tree OFF rather than something with a name you could point at. Here all three are named, the one
     * you are in is lit, and graph to raw columns is one click instead of two.
     *
     * <p>Raw is worth its segment for the reason it was built: two answers to two questions — what the
     * server SENT, and what a client MAKES of it — and the gap between them is where a mapping bug
     * lives. One was reachable only when the other failed, until a disagreement about which compilation
     * to map against drew blanks for every expression field reaching through a foreign key. Comparing
     * the two is how that was found; this is that comparison, on demand, from rows already in hand.
     *
     * <p>RAW IS NOT A SEGMENT, which is the second thing this control learnt. It went in as a third
     * one, and that made it look like a third shape. It is not. Shape — graph or grid — always
     * applies; "which grid" can only be asked OF a grid, and the entities are identical on both
     * readings, so under the tree the question has no meaning at all. It is also the rarest control
     * in this bar by some distance. It now lives on the table it re-reads: see {@link
     * #rawReadingItem}, which also says what that costs.
     *
     * <p>Which segment is offered is per tab, because it describes the answer and not the operator:
     * an answer with no entities behind it cannot be walked, and Tree says so by going dead. The glyph
     * is in {@link Icons#table}.
     */
    private final ToggleButton treeShape = new ToggleButton("Tree");

    private final ToggleButton tableShape = new ToggleButton("Table");

    /**
     * Raw reading, on the table it re-reads rather than on the bar.
     *
     * <p>IT ASKS A DIFFERENT QUESTION FROM THE SEGMENTS. They choose a shape — graph or grid — and that
     * choice always applies. This chooses WHICH GRID, which is a question only a grid can be asked: the
     * entities are identical on both readings, so under the tree it means nothing at all. As a third
     * segment it had to sit there looking available while being about something else, and it is the
     * rarest thing in the bar by some distance.
     *
     * <p>A CheckMenuItem rather than a plain one, because this is a state and not a command: the tick
     * says which reading is on screen, the same job the pressed segment does for shape.
     *
     * <p>The cost is discoverability, and it is a real cost: a right-click menu is invisible until you
     * try it. Two things carry it. The bar's note already names the reading on screen in words ("as a
     * client draws them" / "raw result set"), so the state is never hidden even when its control is;
     * and the Table segment's tooltip says where to find it.
     */
    private final javafx.scene.control.CheckMenuItem rawReadingItem =
        new javafx.scene.control.CheckMenuItem("Raw reading");

    /**
     * The menu every result table carries. ONE instance, shared by every tab.
     *
     * <p>Shared because only one tab is on screen at a time and the tick describes whatever is in
     * front: a menu per tab would be N copies of one piece of state, and syncShapes would have to find
     * the right copy instead of setting the only one.
     */
    private final javafx.scene.control.ContextMenu tableMenu =
        new javafx.scene.control.ContextMenu(rawReadingItem);

    /**
     * The ink each segment's glyph is drawn in — one property per segment, because they differ.
     *
     * <p>A glyph bound to {@link Theme#INK} like every other icon in this window would be the wrong
     * colour on exactly one segment: the chosen one, whose words switch to {@code toolSelectedInk} for
     * contrast against the fill. Two inks inside one button is the kind of thing nobody reports and
     * everybody sees.
     */
    private final javafx.beans.property.ObjectProperty<javafx.scene.paint.Color> treeInk =
        new javafx.beans.property.SimpleObjectProperty<>(javafx.scene.paint.Color.BLACK);

    private final javafx.beans.property.ObjectProperty<javafx.scene.paint.Color> tableInk =
        new javafx.beans.property.SimpleObjectProperty<>(javafx.scene.paint.Color.BLACK);

    /** The three segments joined into one control, built by {@link #buildShapeChoice}. */
    private HBox shapeChoice;

    /**
     * Whether a new answer opens as the tree, remembered across answers and across restarts.
     *
     * <p>Somebody walking a graph is not walking one row of one answer: they run a statement, open
     * what it returned, change the statement and run it again. Dropping back to the grid each time
     * would make the tree something you re-open rather than something you are IN -- the same argument
     * the raw reading's preference is written down for, and the same place it is written.
     */
    private boolean preferExplorer;

    /**
     * Whether the operator's statement claims a DQL runtime, which changes what the SERVER does.
     *
     * <p>The other half of the Raw toggle's question, and not the same half. Raw chooses how rows
     * already fetched are read; this chooses what is asked for. Off — the default and the truth about
     * this tool — the server compiles an expression field into the SQL. On, it sends back the terminals
     * the field is made of and expects the client to assemble them, which is what a Java client with a
     * live domain model does and what a React client does not.
     *
     * <p>It sits on the caller row rather than the result bar because it belongs to the question, like
     * the caller does: both change what is sent, and both make the answer a different answer rather
     * than the same answer shown differently.
     */
    private final ToggleButton dqlRuntime = new ToggleButton("DQL runtime");

    /**
     * {@link #dqlRuntime}'s value, where a run can read it.
     *
     * <p>Volatile and a plain field rather than the button's property: a run reads this from a
     * background thread, and a JavaFX property is not safe to read there. Read ONCE per run, into a
     * local, so that the runner and the table built from its rows cannot be handed different answers
     * by an operator who pressed the button while the statement was in flight — which is the exact
     * disagreement DqlRunner's javadoc warns this flag can cause.
     */
    private volatile boolean useDqlRuntime;

    /**
     * Which reading a NEW answer opens with — remembered across runs and across restarts.
     *
     * <p>So the control is two things, and they are not in conflict. Which reading is on screen is a
     * fact about a TAB: an aggregate has no drawn reading at all, and a window-wide flag claiming
     * otherwise would be a flag that lies about half the tabs. Which reading a new answer opens with is
     * a fact about the OPERATOR, and it survives the tab, the run and the window — because somebody
     * comparing what the server sent against what a client makes of it is not asking that of one
     * statement, and having to press Raw again on every result would make the comparison cost more than
     * the bug it finds.
     *
     * <p>Set only by the toggle, never by an answer arriving. An aggregate comes back as the raw
     * reading because it has no other; letting that write the preference would mean one count(1) turned
     * the whole window raw.
     */
    private boolean preferRawReading;
    private final Button analyze = new Button("Analyze");

    /**
     * The answers on screen, one per tab.
     *
     * <p>There is always at least one, and a run lands in the current one unless it is {@link
     * ResultView#pinned pinned} — see {@link #targetView}. Closing the last tab leaves an empty one
     * rather than an empty pane, so the window never has nowhere to put the next answer.
     */
    private final javafx.scene.control.TabPane results = new javafx.scene.control.TabPane();

    /**
     * One answer: its own grid, its own captured plan, and what produced it.
     *
     * <h3>Why every one of these fields had to leave the window</h3>
     *
     * <p>All of it used to be one set of fields — one table, one plan, one {@code shown}, one
     * {@code capturedText} — which is exactly right while the window holds one answer. The moment it
     * holds several, a field shared between them is a field describing the wrong tab: Copy would send
     * the rows of whichever result ran last rather than the one being looked at, which is this tool's
     * one unforgivable bug in a different costume.
     *
     * <p>{@code message} is here for the same reason. The status bar says "20 rows · as super", and a bar
     * saying that under a grid fetched as somebody else is the plausible-number-from-the-wrong-caller
     * failure the whole window is arranged against. So the bar follows the tab rather than the clock.
     */
    private static final class ResultView {

        final javafx.scene.control.Tab tab = new javafx.scene.control.Tab();
        final TableView<String[]> table = new TableView<>();

        /**
         * Where a captured plan is shown, in place of the rows.
         *
         * <p>Read-only and monospaced, because a plan's indentation is its structure. It takes the
         * table's place within this tab rather than sitting beside it: the answer to "what does this
         * become" is not a second opinion about the rows, it is a different question.
         */
        final javafx.scene.control.TextArea planView = new javafx.scene.control.TextArea();

        /**
         * The entities the rows were drawn from, or null for an answer with none.
         *
         * <p>Held by the TAB and not by the window: a second tab is a second answer, with its own store
         * behind it, and an explorer reading whichever store ran last would show one answer's objects
         * under another's rows.
         */
        java.util.List<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> entities;

        /** The same objects as a graph, built lazily as the operator opens it. */
        final TreeTableView<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> explorer = new TreeTableView<>();

        /**
         * Send the pending changes, and drop them — <b>shown only while there are some</b>.
         *
         * <p>A bar that was always there would be two controls permanently offering to do nothing, and
         * this window's grids are read far more often than they are written to. Appearing is how the
         * tool says a change is being held: the state and its controls arrive together, so there is no
         * moment where something is waiting and nothing on screen says so.
         *
         * <p>BELOW THE CENTRE, so it belongs to the grid and the graph equally. A change made in
         * either is the same change to the same object, and a strip inside one of them would have
         * claimed otherwise.
         */
        final javafx.scene.control.Button saveEdits = new javafx.scene.control.Button("Save…");
        final javafx.scene.control.Button cancelEdits = new javafx.scene.control.Button("Cancel");
        final Label editNote = new Label();
        private final javafx.scene.layout.HBox editStrip = new javafx.scene.layout.HBox(10);

        /**
         * The SQL, in an area of its own — <b>wrapped</b>, unlike the plan below it.
         *
         * <p>They are different kinds of text and want opposite treatment. A plan's indentation IS its
         * tree: {@code -> Nested Loop}, {@code -> Seq Scan}, {@code SubPlan 1} nest by column, so
         * wrapping re-flows the structure into nonsense. The SQL is one long line and is the headline of
         * the whole feature — "what does this statement become" — so leaving it behind a horizontal
         * scrollbar hides the answer. One area could serve either, not both.
         */
        final javafx.scene.control.TextArea sqlView = new javafx.scene.control.TextArea();

        /** Who the capture was for, above both: the first thing to read, and never scrolled away. */
        final Label captureHeader = new Label();

        /**
         * The statement this result came from, above whatever the tab is showing.
         *
         * <p>A TEXT AREA and not a Label, for two reasons that both matter here: it is selectable, so the
         * statement can be copied out with the keyboard without a control of its own; and it scrolls,
         * so a twenty-line statement takes four lines of the pane rather than all of it.
         *
         * <p>Above the holder's centre rather than inside it, so it sits over the rows AND over a
         * captured plan — "what did I ask" is the same question either way.
         */
        final javafx.scene.control.TextArea statementView = new javafx.scene.control.TextArea();

        /**
         * The identity line, kept OUT of the coloured statement.
         *
         * <p>"anonymous — a signed-out visitor · wss://…" is prose, and prose fed to a DQL decorator is
         * lexed as DQL: a host name becomes a path of identifiers, "no session" becomes two unknown
         * words. Worse, this is the line the whole window is arranged around — a result read as
         * somebody else's is the failure it exists to prevent — and it should not be made to look like
         * part of the query it labels.
         */
        final Label statementWho = new Label();

        /**
         * The statement itself, in the same control as the pad and the probe preview.
         *
         * <p>What a result came from IS DQL, and the class and field names in it are the thing being
         * read — which class, which hop, which column. Plain text was the one place left in this window
         * where a statement was shown without the colours that make it legible.
         *
         * <p><b>No refusal red here, deliberately.</b> The editor's red is a PREDICTION: this caller
         * will be refused that name. A result tab has the answer underneath it, so red over a statement
         * that returned eighteen hundred rows would contradict the rows. The decorator's refusal
         * predicates are therefore left at their default of "never", which is what makes this syntax
         * colouring and not a verdict.
         */
        final DqlEditor statementCode = new DqlEditor(KbsDataSource.ID, "");

        /** The identity over the statement, whichever form the statement takes. */
        private final javafx.scene.layout.VBox statementStrip =
            new javafx.scene.layout.VBox(statementWho);

        private final BorderPane planPane;
        private final BorderPane holder = new BorderPane();

        /** The whole capture as one block, for Copy — the split is how it is shown, not how it is kept. */
        String capturedText = "";

        /** The rows on screen, kept so that Copy sends exactly what is being looked at. */
        Result shown;

        /**
         * The same rows rendered the other way, or null when there is only one way to render them.
         *
         * <p>Per tab and not window-wide, unlike Statement and Pin: those answer a question about how
         * the operator wants to work, and this one is a property of the answer being looked at. A tab
         * holding an aggregate has no second reading at all, so a window-wide flag would claim one.
         */
        Result alternate;

        /**
         * What the status bar puts after the note -- the statement's index and its bound values.
         *
         * <p>Kept because the toggle rewrites the note and must not drop the rest: a bar reading "10
         * rows, raw result set" where it used to echo $1=1963 would quietly stop saying what produced
         * the rows, which is the one thing this window exists to keep saying.
         */
        String noteSuffix = "";

        /** Whether this tab is showing a plan rather than rows, which decides what Copy means. */
        boolean planShown;

        /** Whether the graph is on screen in place of the grid. */
        boolean treeShown;

        /** What the status bar says while this tab is the one in front. */
        String message = "";

        /** Whether Run must leave this alone and open a new tab instead. */
        boolean pinned;

        /** What was asked, for the tab's tooltip — a title has room for the caller and little else. */
        String statement = "";

        /**
         * Whether {@link #statement} is something the server could be asked, or only a description.
         *
         * <p>A scenario fills a tab with its name and summary, so the result says what produced it.
         * That is prose, and two things follow that the strip got wrong while this was only inferred
         * from "is it blank": it must WRAP, because prose scrolled sideways one line at a time is prose
         * nobody reads; and Rerun must not offer to repeat it, because repeating it would mean sending
         * an English sentence to the server as DQL.
         *
         * <p>True by default, because every other way a tab gets filled is a statement.
         */
        boolean statementIsExecutable = true;

        /**
         * Which host these rows came FROM, recorded when the run started.
         *
         * <p>On the tab and not read from the picker, and that is a correctness fix rather than tidiness.
         * Copy asks {@code isRecognisedEnvironment} before it will put rows on a clipboard without a
         * prompt, and it used to ask that of whichever slot the picker happened to be on. With one result
         * those were the same thing. With a pinned tab they come apart: run against production, pin,
         * switch the picker to a staging slot, and Copy would have weighed PRODUCTION rows against
         * STAGING's reputation — skipping the prompt entirely, or at best naming the wrong host in it.
         *
         * <p>Null means "no host this tool recognises", which is what an anonymous read resolves to, and
         * which makes Copy ask. That is the safe direction and is deliberately left as it was.
         */
        /**
         * WHO asked and WHERE, frozen when the run started — the identity, not the slot name the tab is
         * titled with.
         *
         * <p>The title says {@code super}, and a slot is a NAME, not a person. Sign out of it and back
         * in as somebody else, which this tool makes a one-click affair, and a second result lands
         * under a title identical to the first one's holding a different caller's reach. Two pinned
         * tabs reading {@code super · 20 rows} and {@code super · 0 rows} would then be a finding about
         * an account change, read as a finding about a query.
         *
         * <p>One value and not six fields, and it lives in {@link ResultOrigin} rather than here: the
         * comparison it answers has been wrong twice, and a rule inside a JavaFX class is a rule
         * nothing can execute without a toolkit — so it could only be argued about in a comment.
         */
        ResultOrigin origin = ResultOrigin.NONE;

        /**
         * Exactly what was bound, so a repeat binds it again without asking.
         *
         * <p>Not read back from {@code lastParameters}, which is keyed by statement and holds the MOST
         * RECENT values for it — run the same statement twice with different values and that map
         * answers for the second run while this tab holds the first. A tab that cannot say what IT was
         * asked with cannot repeat itself.
         *
         * <p>These are values somebody pasted, and this tool asks about real people, so they live
         * exactly as long as the tab and are written nowhere — the same rule the scratchpad already
         * applies by refusing to save them at all.
         */
        String[] typedParameters;

        /**
         * Whether this tab's caller was still available when anybody last looked.
         *
         * <p>A remembered answer rather than one computed wherever it is needed, because
         * {@link #syncRerun} runs off Run's disabled state — which changes on every keystroke in the
         * server box — and the real check opens the session cache under a cross-process lock. A file
         * lock per keystroke is not a price a button's shading should cost.
         *
         * <p>So it is refreshed where the answer can actually change — a tab switch, a window focus, a
         * sign-in, a finished run — and the click itself checks again. The button may therefore be a
         * few seconds optimistic, and never acts on it.
         */
        boolean originLive;

        /** What the tab is called, kept apart so the pin can be re-applied without re-deriving them. */
        String caller = "", outcome = "Nothing run yet";

        /**
         * Whether anything has finished landing in this tab — which is what decides if Pin is offered.
         *
         * <p>NOT {@link #hasSomethingToCopy()}, though the two controls sit side by side and it would be
         * tidy if they agreed. Copy asks "is there anything to put on the clipboard", so it is rightly
         * dark for a read that returned no rows and for one that was refused. Those are exactly the
         * results most worth pinning here: "0 rows as anonymous" beside "20 rows as super" IS the
         * finding, and "refused as fo" beside it is the same finding stated louder. A Pin that went dark
         * on an empty answer would refuse to keep the evidence this tool exists to produce.
         *
         * <p>So it is set when a run or an analysis SETTLES, in any of its endings, and not while one is
         * still in flight.
         */
        boolean answered;

        /**
         * Whether a run is in flight FOR THIS TAB, which is what puts the spinner beside the status line.
         *
         * <p>Not the negation of {@link #answered}: a tab that has never been run has answered nothing
         * either, and a spinner over "Nothing run yet." would be the window claiming to be busy while it
         * sat idle. The two are set by the same pair of methods — {@link #running} raises this, and
         * {@link #settled}, through which every ending already passes, lowers it.
         *
         * <p>Per TAB and not per window, because the bar is per tab: during a batch, clicking back to the
         * answer that already landed shows its row count, and a spinner over a finished count would say
         * that count is still arriving. The tab being filled is the one that spins.
         */
        boolean running;

        /**
         * What an EMPTY table draws, and the two things it can be.
         *
         * <p>"Nothing run yet." is the right word for a tab nobody has asked anything of — and it was
         * also what the middle of the window said for the whole length of a sweep, with five hundred
         * counts going by in the bar underneath. A tab that is waiting and a tab that has never been
         * used are not the same state and were drawn identically.
         *
         * <p>The SAME glyph the status bar turns, so the two are one statement rather than two
         * opinions about whether anything is happening. Its own node and its own transition, because a
         * JavaFX node has a single parent and a placeholder lives inside its table's skin — one shared
         * spinner would be moved from tab to tab by whichever table asked for it last.
         */
        private final Label nothingYet = new Label("Nothing run yet.");
        private final javafx.scene.Node waiting = Icons.spinner(22);
        private final RotateTransition waitingSpin =
            new RotateTransition(Duration.seconds(1), waiting);

        /**
         * Raises or lowers {@link #running}, and with it what the empty table draws.
         *
         * <p>Here rather than at the two call sites, for the reason {@link #running(ResultView, String,
         * String, String)} gives about itself: a flag and the drawing that follows from it, set in one
         * statement, cannot come apart. The pair that sets it — {@code running} and {@code settled} —
         * is already the whole of this tab's life, and every ending passes through the second.
         *
         * <p>STOPPED and put back to zero on the way out, not merely swapped away: an indefinite
         * transition is interpolated every pulse for as long as it plays, whether or not anything can
         * see it, so a spinner left turning behind a finished result is a window that never goes idle.
         * The same reasoning, and the same two lines, as {@code spinStatus}.
         */
        void showRunning(boolean inFlight) {
            running = inFlight;
            table.setPlaceholder(inFlight ? waiting : nothingYet);
            if (inFlight)
                waitingSpin.play();
            else {
                waitingSpin.stop();
                waiting.setRotate(0);
            }
        }

        ResultView() {
            table.setPlaceholder(nothingYet);
            // LINEAR and a full turn a second, as the status bar's is: an eased spinner slows to a stop
            // at the top of every turn, which reads as a program hesitating rather than working.
            waitingSpin.setFromAngle(0);
            waitingSpin.setToAngle(360);
            waitingSpin.setInterpolator(Interpolator.LINEAR);
            waitingSpin.setCycleCount(Animation.INDEFINITE);
            // Otherwise the columns keep their own widths and JavaFX fills what is left with a blank
            // region under a header, which reads as a column the query returned and did not.
            // ALL_COLUMNS rather than FLEX_LAST_COLUMN: the flex policy gives the slack to ONE column,
            // and with no preferred widths set that left `name` filling the table and `country.name` at
            // its 80px default, every value truncated to "Unit...". Here each column asks for what its
            // content needs and the policy scales them together to fill the width.
            table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            // SAVE READS "Save…", because it opens a dialog rather than sending. The ellipsis is the
            // one piece of punctuation in this window carrying a promise: nothing leaves on this click.
            saveEdits.setDefaultButton(false);
            javafx.scene.layout.Region editGap = new javafx.scene.layout.Region();
            javafx.scene.layout.HBox.setHgrow(editGap, javafx.scene.layout.Priority.ALWAYS);
            // PICTURES FOR THE TWO DIRECTIONS, in the set the rest of the window wears: a disk for
            // "send what I typed", an undo arrow for "put it back". Not a tick and a cross -- Cancel
            // here restores the cells rather than dismissing anything, and a cross would have said the
            // opposite of what the button does.
            saveEdits.setGraphic(Icons.save(16));
            cancelEdits.setGraphic(Icons.undo(16));
            // THE BUTTONS NEVER SHRINK. An HBox takes space off whatever will give it, and a Button
            // gives: with the note grown by the server's name the pair came out reading "Can..." and
            // "Sav..." — the two controls that decide whether a write happens, each too short to say
            // which one it is. The note gives instead, which is what a note is for.
            saveEdits.setMinWidth(Region.USE_PREF_SIZE);
            cancelEdits.setMinWidth(Region.USE_PREF_SIZE);
            editNote.setMinWidth(0);
            editStrip.getChildren().setAll(editNote, editGap, cancelEdits, saveEdits);
            editStrip.setAlignment(Pos.CENTER_LEFT);
            editStrip.setPadding(new Insets(6, 8, 6, 8));
            editNote.setWrapText(true);
            planView.setEditable(false);
            planView.setStyle("-fx-font-family: monospace");
            sqlView.setEditable(false);
            sqlView.setWrapText(true);
            sqlView.setStyle("-fx-font-family: monospace");
            captureHeader.setWrapText(true);
            captureHeader.setPadding(new Insets(6, 8, 0, 8));
            // A SplitPane rather than fixed heights: how much SQL there is varies by two orders of
            // magnitude between a one-table read and a scoped one with subselects, and only the reader
            // knows which half they are studying.
            javafx.scene.control.SplitPane capturePane =
                new javafx.scene.control.SplitPane(sqlView, planView);
            capturePane.setOrientation(javafx.geometry.Orientation.VERTICAL);
            capturePane.setDividerPositions(0.28);
            planPane = new BorderPane(capturePane);
            planPane.setTop(captureHeader);
            statementView.setEditable(false);
            // The probe preview's recipe, for the same reason it has one: a statement to READ, in the
            // editor's own colours, that cannot be typed into and does not take focus from the grid.
            statementCode.setEditable(false);
            statementCode.setHighlightCurrentParagraph(false);
            statementCode.setFocusTraversable(false);
            // WRAPPED, AND AS TALL AS WHAT IT HOLDS. It was not wrapped, on the reasoning that a
            // statement's lines are its own and a wrapped line is a lie about where the line ended.
            // That traded a small lie for a bigger one: a horizontal scrollbar on a strip you only
            // READ is a control you must operate to read, and a statement scrolled out of sight is a
            // label that has stopped labelling -- the column a result turns on is as likely to sit at
            // character 200 as at character 20. useContentHeight is the control measuring itself,
            // which also retires a lines × font-height sum that could only ever approximate it.
            statementCode.setWrapText(true);
            statementCode.setUseContentHeight(true);
            statementWho.setWrapText(true);
            statementWho.setPadding(new Insets(4, 8, 2, 8));
            // Re-measured when the strip's width changes, because how many lines WRAPPED prose takes is
            // a fact about the window, not about the text. A statement is not re-measured: its lines are
            // its own and no width changes them.
            statementView.widthProperty().addListener((o, was, is) -> {
                if (!statementIsExecutable)
                    sizeStatement();
            });
            holder.setCenter(table);
            tab.setContent(holder);
            tab.setUserData(this);
        }

        /**
         * Whether the statement above this result marks the names its caller may not read.
         *
         * <h3>Red only where the answer AGREES with it</h3>
         *
         * <p>The strip deliberately had no refusal red: the editor's red is a PREDICTION -- this
         * caller will be refused that name -- and a tab has the answer underneath it, so red over a
         * statement that returned 1825 rows would contradict the rows.
         *
         * <p>That reasoning holds only while the statement SUCCEEDED. When it was refused the
         * prediction and the outcome agree, and the red stops being a guess: it is the explanation,
         * pointing at the name the server would not serve. A refusal reading "this query reads data a
         * client may not" beside an uncoloured statement leaves the operator to find which name it
         * meant, while the pad above has been saying so all along.
         */
        void markRefusals(java.util.function.Predicate<String> refusedClass,
                          java.util.function.BiPredicate<String, String> refusedField) {
            statementCode.setRefusedClass(refusedClass);
            statementCode.setRefusedField(refusedField);
            if (statementIsExecutable && !statementCode.getText().isEmpty())
                statementCode.refreshColours();
        }

        /**
         * Puts the statement above the result, or takes it away.
         *
         * <p>Sized to what it holds, up to four lines. A statement is usually three or four and
         * occasionally twenty, and a strip that grew to twenty would leave no room for the answer it is
         * labelling. Never shown empty: a tab nothing has run in yet has no statement to show, and an
         * empty box above it would look like a control that had failed.
         */
        void showStatement(boolean showing) {
            // THE CALLER FIRST, and never scrolled away -- the same order, and the same reason, as the
            // capture header above a plan: a result read as somebody else's is the failure this whole
            // window is arranged to prevent, so the identity is the first line and the statement is
            // under it.
            String who = origin.describe();
            statementWho.setText(who);
            statementWho.setManaged(!who.isEmpty());
            statementWho.setVisible(!who.isEmpty());
            // TWO FORMS, AND ONLY ONE OF THEM IS DQL. A write run puts prose here -- "write-sweep --
            // every class in the model asked what fo may write" -- and prose lexed as DQL is a line of
            // arbitrary words in field amber. Executable statements get the editor; prose keeps the
            // wrapped text area it always had.
            if (statementIsExecutable) {
                statementCode.setText(statement);
                statementStrip.getChildren().setAll(statementWho, statementCode);
            } else {
                statementView.setText(statement);
                statementView.setWrapText(true);
                statementView.setStyle("");
                sizeStatement();
                statementStrip.getChildren().setAll(statementWho, statementView);
            }
            boolean blank = who.isBlank() && statement.isBlank();
            holder.setTop(showing && !blank ? statementStrip : null);
        }

        /**
         * How tall the strip should be for what is in it, capped at five lines either way.
         *
         * <p>A statement's height is its line count; wrapped prose's is measured, because the number of
         * lines depends on the width the window happens to have. Measured rather than estimated from a
         * character count: "about ninety characters a line" is right for one font at one size and wrong
         * after any change to either, and the symptom would be a strip that clips its last line.
         */
        private void sizeStatement() {
            String text = statementView.getText();
            int lines = statementIsExecutable
                ? text.split("\n", -1).length
                : wrappedLines(text, statementView.getWidth() - 24, statementView.getFont());
            statementView.setPrefRowCount(Math.min(5, Math.max(1, lines)));
        }

        /** Re-paints the statement after a theme flip, as every other coloured thing here is. */
        void refreshStatementColours() {
            if (statementIsExecutable && !statementCode.getText().isEmpty())
                statementCode.refreshColours();
        }

        /** The font size follows the spinner, as the pad and the probe preview do. */
        void setStatementFontSize(int points) {
            statementCode.setFontSize(points);
        }

        /**
         * Puts the strip up with that note, or takes it away when there is nothing waiting.
         *
         * <p>One call does both, so "is anything waiting" is asked in one place and the answer cannot
         * be on screen while the controls are not.
         */
        void showEditStrip(String note) {
            editNote.setText(note == null ? "" : note);
            holder.setBottom(note == null ? null : editStrip);
        }

        /**
         * Paints the strip in the colour of the server these changes would land in.
         *
         * <p><b>The same three channels as the pad's own band</b>, and for a stronger reason than the
         * pad has: this strip is where a write is authorised, so it is the last thing a reader looks
         * at before changing rows in a real database. Colour, THICKNESS (production draws thicker,
         * which survives any colour vision at all) and the word in the note, which survives a
         * monochrome screen. Red and green alone would be the worst available axis for the one fact
         * that matters most here — see {@link Theme#serverFrame}.
         */
        void paintEditStrip(String wash, String frame, double width) {
            editStrip.setStyle("-fx-background-color: " + wash + ";"
                + " -fx-border-color: " + frame + ";"
                + " -fx-border-width: " + width + " 0 0 0;");
        }

        void showRows() {
            holder.setCenter(table);
            planShown = false;
            treeShown = false;
        }

        void showTree() {
            holder.setCenter(explorer);
            treeShown = true;
        }

        void showPlan() {
            holder.setCenter(planPane);
            planShown = true;
        }

        /** Empties the grid, for a run that produced nothing to show. */
        void clearRows() {
            table.getColumns().clear();
            table.getItems().clear();
            shown = null;
        }

        /** Whether Copy has anything to send from this tab. */
        boolean hasSomethingToCopy() {
            return planShown ? !capturedText.isBlank() : shown != null && !shown.rows.isEmpty();
        }
    }

    @Override
    public void start(Stage stage) {
        // FIRST, before any control is built from them. These were read inside buildRerunSetting(),
        // which runs after the result bar -- so the button's tooltip was dressed from a default while
        // the file said otherwise, and a window reopened in the other mode described the wrong one.
        // The same shape as the dark-mode checkbox that came back unticked over a dark window: a view
        // built before the remembered value was read, and nothing to correct it afterwards.
        rerunOpensNewTab = layout.rerunOpensNewTab();
        rerunUsesCurrentSession = layout.rerunUsesCurrentSession();
        this.stage = stage;
        // What was left here last time. The default statement is only for a pad that has never been used.
        String kept = new Scratchpad(Path.of("conf")).load();
        if (kept != null)
            statementBox.setText(kept);
        // Saved a moment after typing stops rather than on every keystroke, and again on the way out so
        // that closing the window never loses what is in it.
        statementBox.onTextChanged(saveSoon::playFromStart);
        // BOTH, and neither alone is enough. Moving the caret does not change the text, and an edit that
        // leaves the caret where it is -- a paste over a selection of the same length, setText from a
        // theme flip -- does not move the caret. What the readout says about WHICH statement it is in
        // can change from either, because a blank line typed above re-cuts the blocks under a caret that
        // never moved.
        statementBox.caretPositionProperty().addListener((o, was, is) -> showCaretPosition());
        statementBox.onTextChanged(this::showCaretPosition);
        showCaretPosition();
        saveSoon.setOnFinished(e -> saveScratchpad());
        // addEventHandler, NOT setOnHiding: that is a single-handler property, so the second thing to
        // want this moment would silently replace the first. The layout wants it too, and the statements
        // would have stopped being saved on the way out without a word.
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDING, e -> saveScratchpad());
        // One connection for the window's life, as the REPL does for a session: connecting is most of what
        // a command spends (0.14s to boot, 0.62s to boot-connect-and-refuse a probe). It also brings the
        // tested refusal with it — ClientRuntime holds a session to ONE server, which matters here because
        // the bus is a process-wide singleton and a second host would otherwise be answered by the first.
        ClientRuntime.startReusingConnections();
        statementBox.setPrefHeight(96);   // about four lines of the 13pt monospaced font set in DqlEditor
        run.setOnAction(e -> runStatement());
        copy.setDisable(true);
        copy.setOnAction(e -> copyToClipboard());
        // Ctrl/Cmd+Enter, because a developer tool that makes you reach for the mouse to run a query is a
        // developer tool people stop using.
        statementBox.setOnKeyPressed(event -> {
            // THROUGH THE SAME GATE AS THE BUTTON. The shortcut used to call runStatement directly,
            // so it ran while Run was disabled -- during a scenario or a sweep, where a statement is
            // not a second connection but a second caller on the same one. The sweep writes what it
            // measures to disk, so a statement interleaved with it can leave a wrong answer recorded.
            if (event.isShortcutDown() && event.getCode().getName().equals("Enter")
                && !run.isDisabled())
                runStatement();
        });

        slotPicker.setConverter(new StringConverter<>() {
            @Override
            public String toString(Caller caller) {
                if (caller == null)
                    return "";
                if (caller.kind() == Kind.SIGN_IN)
                    return "Sign in…";
                if (caller.anonymous())
                    return "anonymous (no session)";
                // Built by the SLOT, not here: this module has no test root, so a row's wording spelled
                // out in a cell factory is wording nothing can check -- and "(expired)" is the word that
                // decides whether picking the row answers a query or asks for a password. The terminal's
                // slot is marked rather than hidden, for the same reason it always was: this window does
                // not change it, and an operator with both open should see at a glance whether they agree.
                return caller.slot().describe() + elsewhereMark(caller);
            }
            @Override
            public Caller fromString(String string) {
                return null; // not editable; a caller is picked, never typed
            }
        });
        // Both the dropped-down list AND the collapsed control, which are two different cells: a ComboBox
        // renders what it is showing with a button cell of its own, so a cell factory alone would put
        // icons in the list and leave the thing you actually look at text-only.
        slotPicker.setCellFactory(list -> callerCell());
        // BOTH EDITORS, because the preview shows a statement that will be run the same way.
        statementBox.setRefusedClass(this::refusedToTheRunningCaller);
        probePreview.setRefusedClass(this::refusedToTheRunningCaller);
        statementBox.setRefusedField(this::refusedColumnToTheRunningCaller);
        probePreview.setRefusedField(this::refusedColumnToTheRunningCaller);
        // A DECORATOR IS ONLY ASKED ABOUT A PARAGRAPH THAT CHANGED, so text already on screen keeps
        // the colours of the caller it was drawn for until a keystroke touches it. Signing in as
        // somebody else has to repaint it, or the pane would be answering for whoever was there
        // before -- which is worse than not answering at all. On the VALUE rather than at the two
        // places that set it: one of those is the startup restore, which runs before a picker's
        // action handler would be listening.
        slotPicker.valueProperty().addListener((o, was, is) -> repaintStatementColours());
        slotPicker.setButtonCell(callerCell());
        // Re-read as the list DROPS DOWN, not once at startup: the terminal beside this window signs in and
        // out while it is open, and a picker that offers a session which expired twenty minutes ago is worse
        // than one that is slow to open.
        slotPicker.setOnShowing(event -> refreshSlots());
        slotPicker.setOnAction(event -> {
            Caller chosen = slotPicker.getValue();
            // An expired slot is not a caller -- there is no token behind it -- so it behaves as the
            // "Sign in…" row does, except that it knows who it is and says so to the dialog. Choosing it
            // IS the request to be that person again, and making it merely selectable would have left the
            // operator on a row that disables Run with no indication of what to do next.
            boolean opensSignIn = chosen != null
                && (chosen.kind() == Kind.SIGN_IN || (chosen.kind() == Kind.SLOT && !chosen.live()));
            if (opensSignIn) {
                Caller resuming = chosen.kind() == Kind.SLOT ? chosen : null;
                // THE HOST IS DECIDED BEFORE THE PICKER IS PUT BACK, and that order is the whole point.
                // ComboBox fires its action handler SYNCHRONOUSLY from setValue, so the line below
                // re-enters this method with the previous caller -- which points the header at ITS slot's
                // server. Anything this branch writes to the header first is therefore undone before
                // openSignIn can read it, and the sign-in went to the previous caller's host while
                // carrying the resumed slot's name: a slot remembered on production would quietly become
                // a staging slot, which is exactly what reading it off the header was supposed to stop.
                // Found in review, after the first attempt at this fix did precisely that.
                ServerEndpoint endpoint = signInEndpoint(resuming);
                // Not a caller: the previous one goes back, so the picker never sits on a row that
                // nobody is asking as.
                slotPicker.setValue(previousCaller);
                // AFTER the restore, so it survives it -- the header should agree with the dialog's title.
                if (resuming != null && resuming.identity().server() != null)
                    serverBox.setValue(resuming.identity().server());
                openSignIn(stage, resuming, endpoint);
                return;
            }
            if (chosen != null) {
                // BEFORE the server change below: that can reload the census for another host, and the
                // reload has to know whom to pick from the callers it finds there.
                boolean switched = noteCallerSwitch(previousCaller, chosen);
                previousCaller = chosen;
                anonymousCaller = chosen.anonymous();
                selectedSlot = chosen.anonymous() ? null : chosen.name();
                // A slot's session belongs to the server it was minted on, so picking one points the
                // header there. Anonymous has no server of its own and keeps whatever is in the header.
                if (!chosen.anonymous())
                    serverBox.setValue(chosen.identity().server());
                // REBUILT AND THEN FOLLOWED, rather than followed alone: the new caller may not be in
                // the list yet, and following cannot pick a name that is not there. Where the header
                // moved, the census reload above has already done both; where it did not -- two slots
                // on one server -- nothing else would.
                if (switched)
                    syncCensusCallers();
                // The door answered the caller that WAS selected. Keeping it here would put one
                // caller's verdicts beside another's name, in a column whose whole claim is "for you".
                forgetDoorAnswer("The caller changed. Ask the door again to see what it decides for"
                                 + " this one.");
                // AND THE ROUTE COMPARISON, for a reason the door's does not have: the picker chooses
                // the SERVER as well as the caller, and a table compared against staging says nothing
                // about production. Red rows left over from the other one would be read as findings.
                forgetRouteDiff("The caller changed, and with it possibly the server. Compare again to"
                                + " see what THIS one registers.");
            }
            showCaller();
        });
        signOut.setOnAction(event -> signOutSelected());
        serverBox.setEditable(true);
        serverBox.setPrefWidth(300);
        serverBox.getEditor().setPromptText("wss://host or http://localhost:8080");
        serverBox.getItems().setAll(knownServers());
        if (!serverBox.getItems().isEmpty())
            serverBox.setValue(serverBox.getItems().get(0));
        serverBox.valueProperty().addListener((o, was, is) -> showCaller());
        serverBox.getEditor().textProperty().addListener((o, was, is) -> showCaller());

        serverLabel = new Label("server", Icons.server(15));
        serverLabel.setGraphicTextGap(6);
        Label asLabel = new Label("as");
        signOut.setGraphic(Icons.signOut(15));
        signOut.setGraphicTextGap(6);
        // NOT SHRINKABLE. An HBox short of width shrinks its children towards their minimums, and the
        // minimum of a Label or a Button is an ellipsis — so "server", "as" and "Sign out" had all become
        // "...". The caller line used to be the one that gave way; now that it lives in the title, the
        // slack goes to a spacer instead, which has nothing to lose by having it.
        for (javafx.scene.control.Labeled fixed : new javafx.scene.control.Labeled[]{serverLabel, asLabel, signOut})
            fixed.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        Region callerSlack = new Region();
        HBox.setHgrow(callerSlack, Priority.ALWAYS);
        dqlRuntime.setSelected(layout.dqlRuntime());
        useDqlRuntime = dqlRuntime.isSelected();
        dqlRuntime.setTooltip(new Tooltip("Claim a DQL runtime: the server sends back the terminals an"
                                          + " expression field is made of, instead of compiling the field"
                                          + " into the SQL. Changes what is asked, so it needs a re-run."));
        dqlRuntime.setOnAction(e -> {
            useDqlRuntime = dqlRuntime.isSelected();
            layout.saveDqlRuntime(useDqlRuntime);
            styleResultToggles();
        });
        // After the slack, so it reads as a modifier on the row rather than as part of the identity
        // group it would otherwise join.
        HBox callerRow = new HBox(8, serverLabel, serverBox, asLabel, slotPicker,
                                  signOut, callerSlack, dqlRuntime);
        callerRow.setAlignment(Pos.CENTER_LEFT);

        // The same treatment as the caller row, for the same reason: a long refusal in the status line
        // had turned Run and Copy into "..." and "C...". The message gives way, the controls do not.
        //
        // EVERY button in both bars, which is the part that was forgotten: Rerun, Statement and Pin were
        // added to the result bar one at a time and none of them joined this list, so a red refusal --
        // which is long, and is exactly when you want to press one of them -- squeezed the three of them
        // to "...", "<> ..." and a pin with no word. A new control in these rows belongs here too.
        for (javafx.scene.control.Labeled fixed : new javafx.scene.control.Labeled[]{
                run, analyze, copy, rerun, treeShape, tableShape, showStatement, pin, dqlRuntime})
            fixed.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        status.setMinWidth(0);
        // The same shapes the React back office uses, so the two tools read as one: /monitor's Analyze
        // button is this same lucide flask. See Icons for why the shapes and not the icon font.
        run.setGraphic(Icons.play(16));
        analyze.setGraphic(Icons.flask(16));
        run.setGraphicTextGap(6);
        analyze.setGraphicTextGap(6);
        // Run and Analyze act on the STATEMENT, so they stay under it. Copy and the status line are about
        // what came BACK -- "20 rows", a refusal, which of three statements ran -- and used to sit up here
        // only because there was nowhere else to put them, reading as a caption on the editor.
        // Right of Run and Analyze, where a code editor's position readout lives, and pushed there by a
        // spacer so it stays put as the buttons change width between themes.
        Region runSlack = new Region();
        HBox.setHgrow(runSlack, Priority.ALWAYS);
        caretPosition.setMinWidth(0);
        HBox runRow = new HBox(8, run, analyze, runSlack, transactionLabel, caretPosition);
        transactionLabel.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        // The starting state written out rather than syncTransactionLabel()'d, because that method now
        // re-draws the caller row as well and the caller row is not built yet. There is no transaction
        // open in a window that has just opened, so there is nothing for it to work out.
        transactionLabel.setVisible(false);
        transactionLabel.setManaged(false);
        // An HBox aligns TOP_LEFT by default, which left the result note floating above the buttons
        // rather than reading as their answer.
        runRow.setAlignment(Pos.CENTER_LEFT);
        // THE BAND, not a border on the editor. A saturated frame drawn tight around a text input is
        // the universal idiom for "this input is invalid" -- and in this window red already has that
        // job, marking a class or column the caller may not read and a refusal in the status bar. A
        // band in the chrome says environment instead, which is where environment belongs, and it adds
        // presence without putting one pixel of colour behind the text the editor's measured contrast
        // ratios depend on.
        serverBand = new StackPane(statementBox);
        // THE WHOLE PAD takes the wash: the caller row, the editor's surround and the Run/Analyze row.
        // Asked for on 2026-12-12 after a band round the editor alone proved too easy to not notice.
        serverPanel = new VBox(6, callerRow, serverBand, runRow);
        VBox top = serverPanel;
        top.setPadding(new Insets(10));
        // The editor takes whatever the bar gives the top half; the caller row and the buttons keep their
        // own height, so dragging down grows the place you type rather than the space around it. On the
        // BAND now, because the band is what the VBox lays out -- left on the editor it would have grown
        // a child whose parent kept its own height, and the pad would have stopped filling the pane.
        VBox.setVgrow(serverBand, Priority.ALWAYS);
        // Two lines' worth. The bar can be dragged to the top, and an editor shrunk to nothing would have
        // no handle of its own to come back from -- unlike the browser, which has its own button.
        statementBox.setMinHeight(40);
        // Copy and the status line, under whatever the answer currently is. They belong to the result,
        // and the status is the window's one line for saying what happened -- a row count, a refusal, a
        // sign-in -- which is what a status bar is and where people look for it.
        copy.setGraphic(Icons.copy(16));
        copy.setGraphicTextGap(6);
        // WORDS, not a pin glyph. Icons here carry lucide's provenance by name and I have no lucide pin
        // path I can vouch for -- and this window already decided, for the expired-caller row, that the
        // difference between two states worth acting on is not one to carry in a picture. "Pinned" also
        // says what it DID, which a pressed icon does not.
        rerun.setGraphic(Icons.rerun(15));
        rerun.setGraphicTextGap(6);
        rerun.setDisable(true);
        // Every reason Run goes dark is a reason this does too, so it listens rather than being told.
        run.disabledProperty().addListener((o, was, disabled) -> syncRerun());
        rerun.setOnAction(e -> rerunStatement());
        describeRerun();
        showStatement.setGraphic(Icons.code(14));
        showStatement.setGraphicTextGap(6);
        showStatement.setSelected(layout.showStatement());
        showStatement.setTooltip(new Tooltip("Show the statement each result came from, above it."));
        showStatement.setOnAction(e -> {
            layout.saveShowStatement(showStatement.isSelected());
            applyShowStatement();
        });
        pin.setGraphic(Icons.pin(14));
        pin.setGraphicTextGap(6);
        pin.setOnAction(e -> pinCurrent(pin.isSelected()));
        pin.setTooltip(new Tooltip("Pin this result: the next Run or Analyze opens a new tab instead of"
                                   + " overwriting it."));
        Region resultSlack = new Region();
        HBox.setHgrow(resultSlack, Priority.ALWAYS);
        // The two ACTIONS together on the left, the two toggles on the right, with the message between
        // them: Copy and Rerun do something, Statement and Pin say how things are.
        treeShape.setTooltip(new Tooltip("Tree: the entities this answer was drawn from, as a graph."
                                         + " Shows only what the query loaded — a field it never fetched"
                                         + " is absent, not blank. Nothing is read from the server."));
        tableShape.setTooltip(new Tooltip("Table: the answer as a client draws it — the columns a"
                                          + " client asked for, in the order it asked for them."
                                          + " Right-click the table for the raw reading."));
        rawReadingItem.setOnAction(e -> toggleRawReading());
        preferRawReading = layout.rawReading();
        preferExplorer = layout.explorerTree();
        treeShape.setOnAction(e -> chooseShape(ResultShape.TREE));
        tableShape.setOnAction(e -> chooseShape(ResultShape.TABLE));
        shapeChoice = buildShapeChoice();
        resultBar = new HBox(8, copy, rerun, status, resultSlack, shapeChoice, showStatement,
                             pin);
        // Listened for rather than called from each place the state changes: selection is set from
        // syncPin, syncRawReading, applyShowStatement and the buttons themselves, and a repaint threaded
        // through all of them is one someone adds a fifth path and forgets. Focus is here for the reason
        // styleResultToggles gives — a stated background takes Modena's ring away.
        for (ToggleButton toggle : new ToggleButton[]{treeShape, tableShape, showStatement,
                                                      pin, dqlRuntime}) {
            toggle.selectedProperty().addListener((o, was, is) -> styleResultToggles());
            toggle.focusedProperty().addListener((o, was, is) -> styleResultToggles());
        }
        resultBar.setAlignment(Pos.CENTER_LEFT);
        resultBar.setPadding(new Insets(6, 10, 6, 10));
        // NO Hgrow, which it used to have. A label that grows to fill the bar paints its background
        // across the whole of it, so a refusal would be a red band from Copy to the right edge whatever
        // it said -- louder, but it reads as a broken layout rather than as a badge. Without it the label
        // takes its own width and the fill hugs the words; a long refusal still shrinks to the space
        // available and ellipsises, because of the minimum width set with the other ones above.
        // Padding HERE and not in the style string: the style is swapped whenever the message changes,
        // so padding inside it would shift the text sideways by eight pixels every time a refusal
        // arrived or cleared. Constant geometry, colours that change.
        status.setPadding(new Insets(3, 8, 3, 8));
        // The spinner's own geometry, set once. The gap is the same six pixels Copy and Rerun put
        // between their icon and their word, so the bar reads as one row whichever of the three is
        // currently wearing a picture.
        status.setGraphicTextGap(6);
        statusSpin.setFromAngle(0);
        statusSpin.setToAngle(360);
        statusSpin.setInterpolator(Interpolator.LINEAR);
        statusSpin.setCycleCount(Animation.INDEFINITE);
        // A hairline so it reads as a bar under the rows rather than a stray button floating below them.
        restyleResultBar();
        // Everything the status line does with its own text happens here, driven off the text property
        // rather than set at the twenty-odd places that write it -- a message added later would otherwise
        // arrive without a tooltip, or black, and nobody would notice which.
        status.textProperty().addListener((o, was, is) -> {
            if (is == null || is.isBlank()) {
                status.setTooltip(null);
                status.setStyle("");
                return;
            }
            styleStatus();
            // NOTHING IS REMEMBERED HERE, and it used to be: every message that passed through the bar
            // was stored on whichever tab happened to be in front. That is right for the twelve that
            // describe a result and wrong for the rest -- "Running 3 of 3…" is posted before the third
            // statement runs, while the SECOND tab is still selected, so it was remembered as the second
            // tab's description and came back whenever somebody clicked on it, over rows that had
            // arrived long before. Sign-outs, forgets and refusals-to-act all did the same thing.
            //
            // So a tab remembers only what describe() tells it to, which is only ever what its own
            // result is. A message added later is transient by default, and transient is the harmless
            // direction: it is replaced by the next thing, rather than outliving it on a stranger's tab.
            // The line still ellipsises -- the Analyze refusal runs to two sentences -- so the whole
            // message is a hover away.
            Tooltip full = new Tooltip(is);
            full.setWrapText(true);
            full.setMaxWidth(520);          // else a long refusal is one unreadable line across the screen
            status.setTooltip(full);
        });
        // The bar sits OUTSIDE the tabs: rows and a captured plan take turns inside whichever tab is in
        // front, while Copy, the status line and the pin stay put and describe the tab you are on.
        results.setTabClosingPolicy(javafx.scene.control.TabPane.TabClosingPolicy.ALL_TABS);
        results.getSelectionModel().selectedItemProperty().addListener((o, was, is) -> showCurrentView());
        addView();
        BorderPane answerPane = new BorderPane(results);
        answerPane.setBottom(resultBar);
        // A bar rather than a BorderPane's fixed top region: how long the statement is and how many rows
        // came back both vary enormously, and only the reader knows which of the two they are studying.
        // VERTICAL orientation is JavaFX's name for items stacked vertically -- the bar itself is
        // horizontal, which is what was asked for.
        SplitPane answerSplit = new SplitPane(top, answerPane);
        answerSplit.setOrientation(javafx.geometry.Orientation.VERTICAL);
        analyze.setOnAction(e -> analyzeStatement());
        // The plan takes the table's place in the CENTRE, so the pane always holds exactly one answer and
        // the status bar below it never moves.
        //
        // Swapping the centre rather than the SplitPane's item is also what keeps the bar where it was
        // dragged, and the difference is not obvious, so both halves were measured. Replacing a SplitPane
        // ITEM makes the pane recompute from the new item's constraints: with the bar at 0.55 in a 700px
        // window, an incoming pane of minimum height 500 moved it to 0.279 and left it there. Changing
        // what sits INSIDE an item that stays put does not: the same pane, the same bar, still 0.550.
        // That is why there is no divider-restoring dance here any more -- there is nothing to restore.
        refreshSlots();
        // Coming back from the terminal is exactly when the answer on screen has gone stale.
        stage.focusedProperty().addListener((o, was, focused) -> {
            if (focused)
                refreshSlots();
        });

        // Both views are built once; the holder swaps which one is in it, so the SplitPane's item never
        // changes and the bar between panel and work never moves because a tool was chosen.
        // THE STATEMENT PANELS FIRST, because the domain browser puts two of their lists in its own
        // tabs and would otherwise be handed nothing to put there.
        //
        // NOT scrollable: the list scrolls itself, and a scroll pane round a ListView gives the panel
        // two scrollbars that fight over one wheel.
        buildStatementPanels();
        domainPanel = buildModelBrowser();
        settingsPanel = scrollable(buildSettingsPanel());
        // The favourites first: it fills savedKeys, which is what the History's stars are drawn from.
        refreshSaved();
        refreshHistory();
        probesPanel = scrollable(buildProbesPanel());
        // NOT wrapped in a scroller, unlike the two above: this panel's diff is a ListView,
        // and a ListView inside a ScrollPane is given unbounded height -- it then grows to fit
        // every row and scrolls nothing, which on a run with a hundred quiet lines is a panel
        // that cannot be read at all. The list scrolls itself; the rest of the view is short.
        sweepPanel = buildSweepPanel();
        endpointsPanel = buildEndpointsPanel();
        routesPanel = buildRoutesPanel();
        writePanel = scrollable(buildWritePanel());
        writeSweepPanel = scrollable(buildWriteSweepPanel());
        scopeTabs = buildScopeTabs();
        sweepTabs = buildSweepTabs();
        hideBrowser.setGraphic(Icons.hidePanel(16));
        hideBrowser.setTooltip(new Tooltip("Hide the panel (the tool buttons on the left bring it back)"));
        // Flat: a full button here would read as an action on the content rather than on the furniture.
        hideBrowser.setStyle("-fx-background-color: transparent; -fx-padding: 2 4 2 4;");
        Region titleSpacer = new Region();
        HBox.setHgrow(titleSpacer, Priority.ALWAYS);
        HBox panelBar = new HBox(6, panelTitle, titleSpacer, hideBrowser);
        panelBar.setAlignment(Pos.CENTER_LEFT);
        panelBar.setPadding(new Insets(10, 10, 0, 10));
        panelHolder.setTop(panelBar);
        panelHolder.setCenter(domainPanel);
        SplitPane root = new SplitPane(panelHolder, answerSplit);
        root.setDividerPositions(0.3);
        wireRememberedLayout(root, panelHolder, answerSplit);
        // The bar sits OUTSIDE the SplitPane, so it stays put when the panel goes away -- which is the
        // whole point of it: something has to remain on screen to bring the panel back.
        BorderPane shell = new BorderPane(root);
        shell.setLeft(buildToolBar());

        // Whoever is signed in comes FIRST, the way a document's name precedes its application — it is
        // what tells two of these windows apart on a crowded desktop, and what the header kept cutting off.
        callerText.addListener((o, was, is) -> stage.setTitle(titleFor(is)));
        stage.setTitle(titleFor(callerText.get()));
        Scene scene = new Scene(shell, 1200, 700);
        // The theme is read before the window is shown, so a dark window opens dark rather than flashing
        // white and then settling -- and apply() keeps listening, which is what makes the checkbox live.
        // The remembered preferences, applied before the window is shown so none of them is visibly
        // corrected a moment later.
        statementBox.setFontSize(layout.editorFontSize());
        probePreview.setFontSize(layout.editorFontSize());
        timeoutMillis = layout.statementTimeoutSeconds() * 1000L;
        Theme.DARK.set(layout.darkMode());
        Theme.apply(scene);
        // The chrome's colours were computed while the controls were being built, which is BEFORE the
        // remembered theme was known -- so a dark window would otherwise open with a light tool bar,
        // a light hairline and a grey caveat, and only correct itself the first time somebody flipped.
        restyleChrome();
        // Added AFTER the initial set, so opening a remembered theme does not re-save it or rebuild the
        // editor's text before anybody has typed in it. Persistence lives here rather than on the
        // checkbox: whoever changes the property is who the theme changed for, and there is one of those.
        Theme.DARK.addListener((o, was, dark) -> {
            layout.saveDarkMode(dark);
            restyleChrome();
            statementBox.refreshColours();
            probePreview.refreshColours();
            repaintServerTabs();
            // The verdict marks are painted by the cell from Theme at RENDER time, so a table already on
            // screen keeps the old theme's red and green over the new background until something causes
            // it to redraw -- and a verdict left in the other theme's red is the one thing on screen that
            // would be hardest to see. refresh() re-runs updateItem for every visible cell, which is the
            // only thing that re-asks Theme.
            for (javafx.scene.control.Tab each : results.getTabs())
                if (each.getUserData() instanceof ResultView view) {
                    view.table.refresh();
                    // A HEADER IS NOT A CELL: it is painted once and refresh() does not re-ask Theme
                    // for it, so without this the field colours above the rows stay in the palette the
                    // window just left.
                    paintHeaders(view);
                    // Same reason, same fix: the tree paints a field's name from Theme at render time.
                    view.explorer.refresh();
                    // And the statement above it, which is painted from Theme exactly as the pad is.
                    // Left out, a pinned tab keeps the other theme's palette over the new background.
                    view.refreshStatementColours();
                }
        });
        stage.setScene(scene);
        stage.show();
    }


    // ------------------------------------------------------------------ the model browser

    /**
     * The bar between the class list and the field table, kept because the layout that remembers where
     * it was left is wired up elsewhere, after the browser has been built.
     */
    private SplitPane browserSplit;

    private final ListView<DomainClass> classes = new ListView<>();
    private final TableView<DomainField> fields = new TableView<>();

    /**
     * The last recorded sweep for the host the header names — read from a file, never from a server.
     *
     * <h3>Why the browser may hold this at all</h3>
     *
     * <p>Because a census is a local properties file, and this panel's promise is that it needs no
     * connection, no session and no server. Reading one keeps that promise exactly: the window can be
     * pointed at nothing, offline, signed out, and still answer "what did a sweep last find here".
     * Running a sweep is the other panel's business, and there is deliberately no run button here.
     *
     * <h3>Per host, and reloaded when the header changes</h3>
     *
     * <p>The census is one file per server because the counts are not comparable across them. So the
     * number beside {@code Person} belongs to whichever host is named above, and when that changes these
     * belong to the old one — which is the same failure as a stale number, arriving by a different door.
     * Keyed by host and reloaded when the host changes, rather than read once at startup.
     */
    private final java.util.Map<String, SweepCensus.Answer> census = new java.util.LinkedHashMap<>();

    /**
     * Each slot's CONFIRMED arm, as the census recorded it — empty for a census taken before arms were
     * written into it.
     *
     * <p>This is what lets a recorded run be judged past the {@code none}/{@code server} tier. A slot
     * NAME is whatever an operator typed and judging on it would be asserting that choice back at them;
     * an arm was read off the token the server minted, and the run that recorded it aborts on a
     * mismatch. Absent, every reader here falls back to the one tier that needs no arm — narrower, and
     * the panels say so rather than going quiet.
     */
    private final java.util.Map<String, SweepCensus.RecordedArm> censusArms =
        new java.util.LinkedHashMap<>();

    /**
     * The arm that may judge this recorded answer, or null when none may.
     *
     * <p>Null for the caller with no session (which has no arm and needs none), for a census that
     * recorded no arm, and — the case the timestamp exists for — for an answer OLDER than the arm
     * beside it. A slot re-signed on the other arm keeps its earlier answers for every root the newer
     * run did not ask, and judging those under the newer arm would be a verdict about a caller that
     * never asked. {@code SweepCensus.RecordedArm} carries the reasoning.
     *
     * <p>Where there is NO answer the window may fall back to the arm its own session proves — see
     * {@link #provedArm}. That is a different claim from judging a measurement and is kept to the case
     * where there is no measurement to judge.
     */
    private VisibilityDeclaration.Arm censusArmFor(String caller, SweepCensus.Answer answer) {
        if (caller == null)
            return null;
        SweepCensus.RecordedArm recorded = censusArms.get(caller);
        if (SweepCensus.armApplies(recorded, answer))
            return VisibilityDeclaration.Arm.ofCode(recorded.code());
        // WITH AN ANSWER IN HAND, the paragraph above is the whole rule and this adds nothing: an answer
        // the recorded arm may not judge is an answer taken by a caller on another arm, and the window's
        // session now says nothing about who asked then. Only the EXPECTATION -- a pair nothing has
        // measured -- may be drawn from a token this window is holding.
        return answer == null ? provedArm(caller) : null;
    }

    /**
     * The arm this window's own session proves for a caller, or null when it proves none.
     *
     * <p>An arm is not a name somebody typed: it is read off the token the server minted, which is why
     * a sweep can judge past the {@code none}/{@code server} tier at all. The sweep is not the only
     * place that token exists, though — this window is signed in with one, and
     * {@code Arm.codeForSession} is the same rule the sweep applies to it. Without this, the panel on a
     * host nobody had swept could name the right caller and still judge almost nothing about them.
     *
     * <p>THREE CONDITIONS, each of them load-bearing. It must be the caller this window is signed in as,
     * because no other slot's token is in hand. The session must be on the host the census is for, since
     * a slot signed in to staging proves nothing about who reads what on production. And it fills an
     * expectation only, never a verdict on something measured.
     */
    private VisibilityDeclaration.Arm provedArm(String caller) {
        if (caller == null || !caller.equals(runningCallerName()))
            return null;
        Caller running = slotPicker.getValue();
        SessionCache.Identity identity = running == null ? null : running.identity();
        if (identity == null || identity.audience() == null || censusHost == null)
            return null;
        if (!censusHost.equals(ServerEndpoint.hostLabel(identity.server())))
            return null;
        // THE SWEEP'S OWN RULE, called and not restated: a cart-link session holds a front-office token
        // and is the guest arm, and a second copy of that here would be a second opinion about it.
        return VisibilityDeclaration.Arm.ofCode(VisibilityDeclaration.Arm.codeForSession(
            identity.audience().tokenCode(), identity.username()));
    }

    /**
     * What every root is DECLARED readable by — the term that makes a verdict possible at all.
     *
     * <h3>Why this panel may hold a judgement when it would not hold one before</h3>
     *
     * <p>The cell below used to refuse to colour its number, and the reason was right: "a census is a
     * RECORD and not a verdict", so red would have been this panel asserting that a measurement was
     * wrong, which is an opinion and not a finding. The declaration is exactly the missing term. A
     * colour now says "this disagrees with what somebody wrote down and signed", which is a fact about
     * two files rather than a view about one.
     *
     * <p>Bundled with the module, so it is present or the build is broken — the same promise the panel
     * already makes about needing no server. Loaded once: it cannot change while the window is open.
     */
    private final VisibilityDeclaration declaration = VisibilityDeclaration.bundled();

    /**
     * Which caller the marks are about — the signed-out one, or a slot the census recorded.
     *
     * <p>It has to be a choice rather than a fixed column, because the judgement is not a property of
     * the ROOT. {@code verdictFor} judges EVERY class in the model for the caller with no session;
     * {@code clientVerdictFor} judges the subset a census recorded an arm for, which is smaller and
     * moves with the run. The counts are deliberately not written here: they were, and they went stale
     * the day twenty classes left the model. One mark per row with no caller named
     * would be read as "this class is open", full stop, which is the one sentence the declaration
     * cannot support.
     */
    private final ComboBox<String> censusCaller = new ComboBox<>();

    /** How much of the list the chosen caller is actually judged on, said rather than left to be counted. */
    private Label censusLegend;

    /**
     * The word before the selector.
     *
     * <p>A FIELD rather than the local it started as, for one reason: {@code restyleChrome} re-states
     * every quiet label on a theme flip, and it can only re-state the ones it can reach. Left local it
     * kept the startup theme's grey — #555555 on #3c3f41, which a headless screenshot measured at
     * 1.42:1 — and it was invisible in exactly one of the two themes, which is the half nobody is
     * looking at when they make the change.
     */
    private Label censusMarksFor;

    /** The host {@link #census} was loaded for, so a reload happens on a change and not on a keystroke. */
    private String censusHost;
    /** The host {@link #sayCensusAge} last read the census for, so a keystroke does not re-read it. */
    private String censusAgeHost;

    /** Why there is nothing to show, when there is nothing — said on screen rather than left blank. */
    private Label censusNote;

    /**
     * The classes and fields this server understands, read from the domain model already in this process.
     *
     * <h3>It costs nothing, and that is the point</h3>
     *
     * <p>The snapshot is a resource in this build and is loaded for compiling statements anyway, so the
     * browser needs no connection, no session and no server. Pointed at nothing at all it still answers
     * "what is this field called" — which is most of what anybody opens a schema tree for.
     *
     * <h3>What it is NOT, said on the screen rather than in a comment</h3>
     *
     * <p><b>This is the model, not the database.</b> Tables with no entity — {@code series},
     * {@code mate_invite_token}, {@code webauthn_credential}, {@code bo_device} — do not appear here at
     * all, and a column missing from the snapshot does not resolve in DQL whatever the database holds.
     * A browser that quietly omitted those would be worse than none, because the omission looks exactly
     * like absence. The authority for the tables themselves is
     * {@code scripts/kbs-database-structure.sql}, and the label under the list says so.
     *
     * <p>One limit worth knowing and not worth fixing here: <b>deprecated fields are listed like any
     * other.</b> The loader reads a {@code deprecated} flag per field, but {@code DomainField} has no
     * constructor parameter for it, so the flag dies in the builder and nothing downstream can see it
     * — 16 fields in this model. Marking them means changing {@code webfx-stack-fork}, which feature
     * work does not do; it is a note for whoever next has reason to open that module.
     */
    private javafx.scene.Node buildModelBrowser() {
        TextField filter = new TextField();
        filter.setPromptText("filter classes…");
        classFilter = filter;
        onlyReadable = new javafx.scene.control.CheckBox("Only readable");
        onlyReadable.setSelected(layout.onlyReadable());
        onlyReadable.setTooltip(new Tooltip(
            "Shows only the classes the caller in the selector below is DECLARED to read.\n\n"
            + "The declaration, not a measurement: 545 answers were recorded for 96 of 109 classes,"
            + " so a measured filter would have nothing to say about the rest.\n\n"
            + "A row that DISAGREES with the declaration is never hidden, nor is one no declaration"
            + " judges at all. Those are the findings this panel exists to show, and a filter that"
            + " swallowed them would make the list lie by omission."));
        classes.setPlaceholder(new Label("The domain model is not loaded."));

        // Three of the four columns the terminal's `describe` prints, spelled by the same code, so the
        // two front ends cannot come to disagree about what a field is called or what type it has.
        //
        // THE FOURTH IS THE SQL COLUMN NAME, and it is not shown here. What you write in DQL is the
        // field name beside it, so `column` is a second spelling of the same thing on every row that
        // follows the convention and a quarter of a 330px pane either way. The terminal keeps it: it
        // has the width, and there a grid is what somebody reads a schema out of. The name is still
        // READ here -- it is what the deny list names, and the padlock below is looked up by it.
        int[] shown = {0, 2, 3};
        int[] widths = {120, 70, 90};
        List<TableColumn<DomainField, String>> built = new java.util.ArrayList<>();
        for (int c = 0; c < shown.length; c++) {
            int index = shown[c];
            TableColumn<DomainField, String> cell = new TableColumn<>(DomainModelDescription.FIELD_HEADERS[index]);
            cell.setCellValueFactory(f -> new SimpleStringProperty(
                DomainModelDescription.describe(f.getValue())[index]));
            cell.setPrefWidth(widths[c]);
            cell.setMinWidth(40);
            // THE SAME TWO COLOURS THE EDITOR USES two inches away. A field name is a field name and
            // the class a foreign key points at is a class, and a panel that spelled them in a
            // different colour from the statement pane would be teaching two vocabularies for one
            // model. The type column is left alone: a type is not a name in the schema.
            //
            // Read at render time rather than captured, so the refresh that already follows a theme
            // flip repaints them.
            if (index == 0 || index == 3)
                cell.setCellFactory(column -> new TableCell<>() {
                    @Override
                    protected void updateItem(String value, boolean empty) {
                        super.updateItem(value, empty);
                        setText(empty ? null : value);
                        // THE ARROW IS A WAY THROUGH. The column already names the class a foreign key
                        // points at; following it by hand means reading the name, typing it into the
                        // box above and discovering a tick is hiding it.
                        //
                        // Only when the model HOLDS that class: a name no class answers to would be
                        // a link to nowhere, and a cursor that changes over a word promises something.
                        //
                        // classNamed, NOT markOfClassNamed: the latter is null for a class no rule
                        // judges, and that is a fact about the declaration rather than about whether
                        // the class exists. Asking it here would have left the arrow dead on exactly
                        // the classes nothing has been declared about -- the ones worth looking at.
                        boolean leadsSomewhere = index == 3 && !empty && classNamed(value) != null;
                        setCursor(leadsSomewhere ? javafx.scene.Cursor.HAND : null);
                        setOnMouseClicked(!leadsSomewhere ? null : e -> {
                            String said = showClassNamed(getItem());
                            if (said != null)
                                status.setText(said);
                            // CONSUMED, or the table's own double-click handler fires too and puts
                            // this field's NAME in the pad on the way past -- one click doing two
                            // unrelated things, one of which edits the operator's working text.
                            e.consume();
                        });
                        paint();
                    }

                    // Selection does not go through updateItem, and it is what decides the colour
                    // below, so the cell has to hear about it separately.
                    @Override
                    public void updateSelected(boolean selected) {
                        super.updateSelected(selected);
                        paint();
                    }

                    private void paint() {
                        // UNDERLINED, because colour alone does not say "clickable" -- and this column
                        // is already coloured for a different reason, so the colour is spoken for.
                        setUnderline(getCursor() == javafx.scene.Cursor.HAND);
                        // A SELECTED ROW KEEPS ITS OWN INK. These colours are picked against the
                        // list's background; measured on the selection bar they are 1.68:1 to 2.48:1,
                        // which is legible as a shape and not as text. Clearing the style rather than
                        // naming a colour for that case leaves exactly what the row showed before any
                        // of this, instead of guessing at Modena's ladder.
                        setStyle(isEmpty() || isSelected() ? "" : "-fx-text-fill: " + cssOf(ink()) + ";");
                    }

                    /**
                     * What kind of name it is, unless the caller cannot READ it, which outranks that.
                     *
                     * <p>The same red as the padlock two columns left, because one colour should keep
                     * one meaning: a reader who learns it on a glyph should not have to learn it again
                     * on a word. It is the mark's own ink, not a red picked to match it.
                     */
                    private javafx.scene.paint.Color ink() {
                        if (index == 0) {
                            DomainField field = getTableRow() == null ? null : getTableRow().getItem();
                            return field != null && fieldMark(field).access() == VisibilityMark.Access.SHUT
                                   ? Theme.badMark() : Theme.syntax().field();
                        }
                        // The ARROW column names another class, so it answers the question that class
                        // would answer in the list above: a foreign key pointing somewhere unreadable
                        // is exactly what somebody planning a statement needs to see before writing it.
                        VisibilityMark.Mark target = markOfClassNamed(getItem());
                        return target != null && target.access() == VisibilityMark.Access.SHUT
                               ? Theme.badMark() : Theme.syntax().entity();
                    }
                });
            built.add(cell);
        }
        // In one go, like the result table's: a constrained policy runs on every change to the column
        // list, so adding them one at a time would stretch the first to fill the pane and starve the
        // rest. This loop escapes that today only because the policy is set on the next line rather than
        // before it — which is not a thing to leave resting on the order of two statements.
        fields.getColumns().add(fieldLockColumn());
        fields.getColumns().add(fieldWriteColumn());
        fields.getColumns().addAll(built);
        // BY NAME, and as a real sort order rather than a sorted copy of the list: the header carries
        // the arrow, so the order is visible and somebody who wants the model's own order can take it
        // back by clicking. A class holds its fields in the order KBS2's script declares them, which
        // is neither alphabetical nor stable across a regeneration -- fine for `describe`, where you
        // read the whole thing, and wrong for 67 fields you are hunting one name in.
        // THE KEY FIRST, then everything else as before. The id is what every other row hangs off --
        // it is what a foreign key elsewhere points AT, and the first thing somebody writing a
        // statement reaches for -- and alphabetically it lands in the middle of the f-to-l names,
        // which is the one place nobody looks for it.
        //
        // A COMPARATOR rather than a second sort column, so one click on the header still reverses
        // the whole table. Reversed, the key goes last: that is what reversing an order means, and a
        // row pinned through a reversal would be a table that disobeys its own arrow.
        built.get(0).setComparator((left, right) -> {
            String key = idFieldOfBrowsedClass();
            if (key != null && key.equals(left) != key.equals(right))
                return key.equals(left) ? -1 : 1;
            // DELEGATED, not re-implemented: everything that is not the key must sort exactly as it
            // did, and the column's own comparator is what "as it did" means.
            return TableColumn.DEFAULT_COMPARATOR.compare(left, right);
        });
        fields.getSortOrder().add(built.get(0));
        // Divided among the four rather than left at their preferred widths: this pane is a third of the
        // window, the four together want more than that, and a SplitPane CLIPS what does not fit rather
        // than shrinking it. Unconstrained, 'type' and the foreign class were simply off the edge.
        fields.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        fields.setMinWidth(0);
        fields.setPlaceholder(new Label("Pick a class."));

        classes.getSelectionModel().selectedItemProperty().addListener((o, was, is) -> {
            fields.getItems().clear();
            if (is != null)
                fields.getItems().addAll(is.getFields());
            // SORTED BY HAND, because a TableView does not sort itself when its ITEMS change: sort()
            // runs on a change to the sort order, the sort type or a comparator, and nothing else.
            // Without this line the first class picked came out in name order (the table was sorted
            // when the column was added, with nothing in it) and every class after it came out in
            // the model's order -- which is the worst of the two, since the column header goes on
            // claiming a sort that is no longer there.
            fields.sort();
            refreshBrowsedClass();
        });
        // Double-click writes a statement rather than running one: the operator reads it before it goes to
        // a server, which is the habit this tool wants — especially the one pointed at production.
        //
        // APPENDED, not substituted. It replaced the box wholesale until 2026-12-11, so a second
        // double-click destroyed the statement you had just written — and the box is a scratchpad
        // people build several statements in, which is why they are blank-line separated at all.
        classes.setOnMouseClicked(event -> {
            DomainClass selected = classes.getSelectionModel().getSelectedItem();
            if (event.getClickCount() == 2 && selected != null)
                statementBox.appendStatement(selectStatementFor(selected));
        });
        fields.setOnMouseClicked(event -> {
            DomainField selected = fields.getSelectionModel().getSelectedItem();
            if (event.getClickCount() == 2 && selected != null)
                statementBox.insertAtCaret(selected.getName());
        });

        // WHAT A SWEEP LAST FOUND, per class, from the file -- see the census fields above for why a
        // panel that promises to need no server may hold this. The cell is the only place the two facts
        // meet: the model says the class exists, the census says what it answered a visitor.
        classes.setCellFactory(list -> new ListCell<>() {
            // The name label of the row this cell is showing, kept because its colour depends on the
            // SELECTION as well as on the item, and a selection change does not call updateItem.
            private Label painted;
            private boolean paintedPlain;
            private javafx.scene.paint.Color paintedInk;

            @Override
            protected void updateItem(DomainClass item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    setTooltip(null);
                    // CLEARED, not left: a ListCell is recycled down the whole list as it scrolls, so a
                    // background set on one row would otherwise follow the cell onto every later one.
                    setStyle(null);
                    painted = null;
                    return;
                }
                // The ANSWER is this cell's own business — it prints it beside the name — while the
                // MARK comes from the one computation the filter reads too.
                SweepCensus.Answer answer = census.get(keyFor(item.getName(), chosenCaller()));
                VisibilityMark.Mark mark = classMark(item);
                // THE PADLOCK HAS ALREADY SAID IT. "refused: guest tier" beside a shut padlock, on a
                // panel whose selector says `g · guest` two inches above, is the same fact written three
                // times -- and it was written on half the rows at once, which is what made the column
                // hard to read. So a refusal BY THE TIER drops its words when it is the refusal that was
                // declared. Every other outcome keeps them, because each names something the selector
                // does not: `denied` is the client read deny list, `token bound` a rule of its own,
                // `absent` a table the database does not have, and a word this build does not know is a
                // census from a later version of the tool.
                boolean quiet = refusedByTheTier(answer)
                                && mark.standing() == VisibilityMark.Standing.AS_DECLARED;
                Label recorded = new Label(answer == null ? "—" : quiet ? "" : readAnswer(answer));
                Label name = new Label(item.getName());
                // A WHOLE ROW, not a red glyph. The colour of the mark now says open or shut, so the
                // disagreement needed somewhere else to live, and a row is the right size for it: it is
                // the thing that is wrong, and it is visible from the other side of the room while a
                // 13px padlock is not. Bold with it, so the two states do not differ in colour alone --
                // Theme.problemRow says the rest.
                if (mark.disagrees()) {
                    setStyle("-fx-background-color: " + Theme.problemRow() + ";");
                    paintName(name, true, null);
                    // The number is EVIDENCE on this row rather than background detail, so it is not
                    // greyed here: "49,667" is what the finding consists of.
                    recorded.setStyle(null);
                } else {
                    setStyle(null);
                    // RED WHEN THE CALLER CANNOT READ IT, in the padlock's own ink. The glyph beside
                    // it already says so, and said it alone until now -- which is a 13px shape doing
                    // the work on a list of 109 rows that is mostly scanned, not read.
                    paintName(name, false, mark.access() == VisibilityMark.Access.SHUT
                                           ? Theme.badMark() : Theme.syntax().entity());
                    // STILL MUTED, and the change from "never coloured" is worth stating rather than
                    // just making. The number is a RECORD: 49,667 beside Person is what somebody read
                    // last time they looked, and painting IT red would assert the measurement is wrong.
                    // What carries the comparison is the row, not the number in it. The diff panel
                    // still owns the other comparison, against the previous run.
                    recorded.setStyle("-fx-text-fill: " + Theme.muted() + ";");
                }
                // A COLUMN, not a suffix. ContentDisplay.RIGHT puts the graphic directly after the
                // text, so every answer started at a different x and 137 rows could not be read down.
                // The spacer is what makes them line up, which is the whole point of showing them here.
                Region gap = new Region();
                HBox.setHgrow(gap, Priority.ALWAYS);
                // THE PADLOCK FIRST, which is the one position in this row that needs no spacer to
                // line up. It sat between the name and the answer until 2026-12-08, where its x was
                // whatever the answer's width left it -- and once a declared tier refusal stopped
                // carrying words, the step between "" and "refused: no session" was 115px and the
                // column visibly staggered. The glyph is what gets scanned down 137 rows, so it is
                // what has to line up.
                //
                // It is read against the CLASS NAME there, and an earlier note in this place argued
                // that against the position. The pair is one statement either way -- "Person, open,
                // 49,667" -- and leading with the lock is how every file browser states the same
                // thing; what the panel is a list of is roots, not answers. The answer still lines up
                // on its own, right-aligned against the cell's edge by the spacer.
                // THE WRITE BAN, from the DECLARATION and not computed. A class is marked when
                // ClientWriteSecrets.denyTable names its table — the same sentence its field rows
                // carry — rather than when every column of it happens to be denied. The two pick out
                // the same eleven classes today (nothing reaches "all columns denied" by accumulation;
                // FrontendAccount comes closest at 14 of 17), but they are different claims: a class
                // that became fully denied column by column would light up as though its TABLE were
                // denied, and the next column added to it would be writable with the mark still on.
                // That is the whole-table trap the anonymiser classification warns about, drawn in a
                // list.
                //
                // A SLOT of fixed width, not a glyph added only when there is one: the names have to
                // line up down 109 rows, and a child present on eleven of them would shift every name
                // beside it — undoing exactly what the padlock's position note above is about.
                StackPane writeSlot = new StackPane();
                writeSlot.setMinWidth(13);
                writeSlot.setPrefWidth(13);
                writeSlot.setMaxWidth(13);
                if (item.getSqlTableName() != null
                    && WriteColumnRules.deniedTables().contains(item.getSqlTableName())) {
                    writeSlot.getChildren().add(Icons.writeDenied(13, Theme.badMark()));
                    // ON THE SLOT, not on the row: the row's tooltip is about reading, and merging the
                    // two would make one paragraph answer two different questions.
                    Tooltip.install(writeSlot, new Tooltip(
                        "No client may write the " + item.getSqlTableName() + " table at all — the"
                        + " server writes it, through the flows that prove who is asking.\n\nAn"
                        + " unmarked class is NOT thereby writable: whose row a client may write is"
                        + " decided per row and per session, and only a write sweep measures that."));
                }
                HBox row = new HBox(4, mark.glyph(), writeSlot, name, gap, recorded);
                row.setAlignment(Pos.CENTER_LEFT);
                setText(null);
                setGraphic(row);
                setTooltip(tooltipFor(item.getName(), mark));
            }

            // Selection does not go through updateItem, and it is one of the two things that decide
            // the name's colour, so the cell has to hear about it separately.
            @Override
            public void updateSelected(boolean selected) {
                super.updateSelected(selected);
                if (painted != null)
                    paintName(painted, paintedPlain, paintedInk);
            }

            /**
             * The class name in the colour a class name has in the STATEMENT PANE two inches away.
             *
             * <p>Two rows keep their own ink instead. A SELECTED row, because the syntax colours are
             * picked against the list's background and measure 1.99:1 on the selection bar — legible
             * as a shape, not as text. And a row that DISAGREES, whose background is the finding: the
             * purple measures 4.34:1 on the light theme's problem row, just under the 4.5:1 the rest
             * of this palette holds to, and that row has something more urgent to say than what kind
             * of name it is carrying.
             *
             * <p>In both cases the style is CLEARED rather than given a colour of its own, so the row
             * shows exactly what it showed before any of this, rather than a guess at Modena's ladder.
             */
            private void paintName(Label name, boolean plain, javafx.scene.paint.Color ink) {
                painted = name;
                paintedPlain = plain;
                paintedInk = ink;
                String weight = plain ? "-fx-font-weight: bold;" : "";
                name.setStyle(plain || isSelected() || ink == null ? weight
                    : weight + "-fx-text-fill: " + cssOf(ink) + ";");
            }
        });

        List<DomainClass> all = DomainModelDescription.classes(KbsDataSource.ID);
        allClasses = all;
        filter.textProperty().addListener((o, was, is) -> applyClassFilter());
        onlyReadable.selectedProperty().addListener((o, was, is) -> {
            layout.saveOnlyReadable(is);
            applyClassFilter();
        });
        classes.getItems().setAll(all);
        // A RESTORED TICK HAS TO TAKE EFFECT. The box is set before these listeners exist -- so that the
        // panel never shows itself unticked while remembering otherwise -- which means nothing has run
        // the filter, and the line above has just put all 109 classes in the list. Without this the
        // window would open ticked and unfiltered, each half contradicting the other.
        applyClassFilter();

        caveat = new Label("The MODEL, not the database: a table with no entity is absent here, and a"
                                 + " column missing from the snapshot does not resolve in DQL. For the"
                                 + " tables themselves see scripts/kbs-database-structure.sql.");
        caveat.setWrapText(true);
        caveat.setStyle("-fx-text-fill: " + Theme.muted() + ";");

        // The two halves of the browser shared the leftover height equally because both grew. Which of
        // them you want is a question about what you are doing -- scanning 140 class names, or reading
        // Document's 67 fields -- so it becomes a bar. Each keeps a couple of rows' worth of floor: the
        // pane has no handle of its own to recover a half that was dragged away.
        classes.setMinHeight(60);
        fields.setMinHeight(60);
        // THE DRILL-DOWN IS THREE ANSWERS TO ONE QUESTION. What this class HAS is the model's answer,
        // and it was the only one here; what has been ASKED of it, and what somebody KEPT about it,
        // are the two the operator brings. They belong behind the same selection rather than in a
        // panel you leave this one to reach, because all three are about the row above.
        javafx.scene.control.Tab fieldsTab = new javafx.scene.control.Tab("Fields", fields);
        classSavedTab = new javafx.scene.control.Tab("Favourites", classSavedPanel);
        classHistoryTab = new javafx.scene.control.Tab("History", classHistoryPanel);
        // THE RAIL'S OWN GLYPHS for the two that have one, so the star on a tab is the star on the
        // tool is the star on a row: one mark, one meaning, wherever it is drawn. At 13 rather than
        // the rail's 18 -- a tab's label is text height, and a glyph drawn larger than the word
        // beside it reads as a button that has landed in the tab strip.
        fieldsTab.setGraphic(Icons.list(13));
        classSavedTab.setGraphic(Icons.star(13));
        classHistoryTab.setGraphic(Icons.history(13));
        javafx.scene.control.TabPane drill = new javafx.scene.control.TabPane(
            fieldsTab, classSavedTab, classHistoryTab);
        // UNCLOSABLE, all three: they are views of one selection, not documents. A tab closed by
        // accident has no way back short of restarting the window.
        drill.setTabClosingPolicy(javafx.scene.control.TabPane.TabClosingPolicy.UNAVAILABLE);
        drill.setMinHeight(60);
        drill.setMinWidth(0);
        browserSplit = new SplitPane(classes, drill);
        browserSplit.setOrientation(javafx.geometry.Orientation.VERTICAL);
        // The header belongs to the PANEL and not to this view: one bar, naming whichever tool is open,
        // with one way out. Two views each carrying their own header would be two headers to keep in step
        // — and a hide button cannot be in two places anyway, a JavaFX node having one parent.
        // NAMED, like every other panel. The header is the only thing telling you which view is open,
        // and "137 classes" said what was in it without saying what it was.
        domainTitle = "Domain · " + all.size() + " classes";
        censusNote = new Label();
        censusNote.setWrapText(true);
        censusNote.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        censusNote.setMaxWidth(Double.MAX_VALUE);
        censusNote.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        refreshCensus();
        // The census belongs to ONE host, so when the header names another these numbers are the old
        // host's. Both listeners, because the box is editable: picking a remembered server fires the
        // value, typing one fires the editor, and a panel that updated on only one of them would show
        // staging's counts under production's name for whichever way somebody happened to switch.
        serverBox.valueProperty().addListener((o, was, is) -> refreshCensus());
        serverBox.getEditor().textProperty().addListener((o, was, is) -> refreshCensus());

        Button copyClasses = new Button("Copy list");
        copyClasses.setTooltip(new Tooltip("Every class and its last recorded answer, as"
                                           + " tab-separated text."));
        copyClasses.setOnAction(e -> copyClassList());
        // On its own row rather than beside the note: this panel is about 330px wide, and a button
        // sharing that line took 80 of them off a note that wraps -- five short lines where there were
        // three. An action at the bottom right is where one goes anyway.
        Region copySpacer = new Region();
        HBox.setHgrow(copySpacer, Priority.ALWAYS);
        HBox copyRow = new HBox(copySpacer, copyClasses);

        // WHICH CALLER THE MARKS ARE ABOUT. Editable would be wrong -- the items are the callers the
        // census actually holds, and a typed name would mark every row "nothing recorded" with no way
        // to tell that from a root nobody swept.
        censusCaller.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(censusCaller, Priority.ALWAYS);
        censusMarksFor = new Label("marks for");
        censusMarksFor.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        HBox callerRow = new HBox(6, censusMarksFor, censusCaller);
        callerRow.setAlignment(Pos.CENTER_LEFT);
        censusLegend = new Label();
        censusLegend.setWrapText(true);
        censusLegend.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        censusLegend.setMaxWidth(Double.MAX_VALUE);
        censusLegend.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        syncCensusCallers();
        // The mark is decided per cell from the chosen caller, so changing it has to redraw them --
        // refresh() and not a repopulate, for the reason sayCensus gives: the filter owns the items.
        censusCaller.valueProperty().addListener((o, was, is) -> {
            // A choice made here by hand wins over the session picker's until the next session switch.
            // Every change the code makes itself is flagged, so anything else is a hand pick.
            if (!censusCallerSetByCode)
                censusCallerWanted = null;
            sayCensusLegend();
            // RE-FILTERED, but only while the box is ticked — which is the only time the membership
            // depends on the caller at all. A refresh redraws the padlocks on the rows ALREADY THERE,
            // so without this the previous caller's list would stay on screen wearing the new caller's
            // marks: a half-true list, worse than no filter, and the same hazard the note below raises
            // for the fields. Unticked, the name filter is the whole predicate and nothing here can
            // change what belongs, so the plain repaint is both right and cheaper.
            if (onlyReadable != null && onlyReadable.isSelected())
                applyClassFilter();
            classes.refresh();
            // AND THE FIELDS, whose padlocks are their class's: the caller changed under them too, and
            // a half-repainted panel is worse than one that does not repaint at all -- Person's fields
            // would be answering about the guest while Person itself answered about the member.
            fields.refresh();
        });

        HBox.setHgrow(filter, Priority.ALWAYS);
        HBox filterRow = new HBox(6, filter, onlyReadable);
        filterRow.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(6, filterRow, browserSplit, callerRow, censusLegend, censusNote, caveat,
                            copyRow);
        box.setPadding(new Insets(10));
        // Without this the box is as wide as its widest child wants to be, the divider clips it, and the
        // caveat — which does wrap — wraps at a width nobody can see and shows one truncated line.
        box.setMinWidth(0);
        classes.setMinWidth(0);
        caveat.setMaxWidth(Double.MAX_VALUE);
        // And it must KEEP the height its wrapping needs. A VBox short of vertical space shrinks its
        // children towards their minimums, and a Label's minimum is one line — so the list and the field
        // table, which both want 400px and between them want more than this pane has, were squeezing the
        // caveat down to a single truncated line however correctly it wrapped.
        caveat.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        VBox.setVgrow(browserSplit, Priority.ALWAYS);
        return box;
    }

    /**
     * The field table's padlock: what the caller in the selector may read of THIS column.
     *
     * <h3>What it adds to the class's padlock, which is most of what it says</h3>
     *
     * <p>Read scope is declared per root, so a field's answer is its class's answer — the column is a
     * row of the same padlock repeated, and that repetition is the point: the handful of columns that
     * differ differ visibly. A column in the client read deny list is shut on a class the caller reads
     * freely, which is the one rule in this build that names a column and the one thing this column
     * can show that the one above it cannot. {@link VisibilityMark#ofField} holds the rule and its
     * caveats; nothing is decided here.
     *
     * <h3>First, narrow, and not sortable</h3>
     *
     * <p>First for the reason the class list's is first — the glyph is what gets scanned down a column
     * and it lines up without a spacer there. Pinned to one width by min/pref/max together with
     * {@code setResizable(false)}, because the constrained resize policy hands the pane's slack to
     * every resizable column and would make a 13px padlock a quarter of the table. Not sortable: the
     * header is blank, so a click on it would reorder the table with nothing on screen saying why.
     */
    private TableColumn<DomainField, DomainField> fieldLockColumn() {
        TableColumn<DomainField, DomainField> lock = new TableColumn<>("");
        lock.setCellValueFactory(f -> new SimpleObjectProperty<>(f.getValue()));
        lock.setSortable(false);
        lock.setResizable(false);
        lock.setMinWidth(24);
        lock.setPrefWidth(24);
        lock.setMaxWidth(24);
        lock.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(DomainField item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setTooltip(null);
                    return;
                }
                VisibilityMark.Mark mark = fieldMark(item);
                setGraphic(mark.glyph());
                setTooltip(new Tooltip(mark.sentence()));
            }
        });
        return lock;
    }

    /**
     * The field table's ban: a column NO client may write, whatever session it has.
     *
     * <h3>Why it is not the padlock's second colour</h3>
     *
     * <p>The padlock beside it answers "may this caller READ the column", and it answers for the caller
     * in the selector. This answers "may any client WRITE it", and it has no caller in it at all — the
     * client write deny list is absolute, registered at boot, the same for a visitor and for a verified
     * back office. Two questions that differ in both the verb and the subject do not belong in one glyph,
     * so this is a ban in its own column rather than a second ink on the lock.
     *
     * <h3>Marked when denied, BLANK otherwise — which is the whole design</h3>
     *
     * <p>A column with no mark is not a column the caller may write. Whose row a client may write is
     * decided per row and per session by the application's write rules, and the sweep is what measures
     * that. Drawing an open mark here would turn "no absolute rule names this column" into "writable",
     * and somebody would read a green row as permission. Blank says only what it knows: nothing
     * unconditional refuses this one.
     *
     * <p>Narrow, pinned and unsortable for the reasons {@link #fieldLockColumn} gives, and second so the
     * two glyph columns sit together rather than with a text column between them.
     */
    private TableColumn<DomainField, DomainField> fieldWriteColumn() {
        TableColumn<DomainField, DomainField> ban = new TableColumn<>("");
        ban.setCellValueFactory(f -> new SimpleObjectProperty<>(f.getValue()));
        ban.setSortable(false);
        ban.setResizable(false);
        ban.setMinWidth(24);
        ban.setPrefWidth(24);
        ban.setMaxWidth(24);
        ban.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(DomainField item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setTooltip(null);
                    return;
                }
                WriteColumnRules.Verdict verdict = WriteColumnRules.of(
                    item.getDomainClass().getSqlTableName(), item.getSqlColumnName());
                if (!verdict.marked()) {
                    setGraphic(null);
                    setTooltip(null);
                    return;
                }
                if (verdict.rule() == WriteColumnRules.Rule.NO_COLUMN) {
                    // A DASH, not a muted glyph. Muted in the padlock column beside this one means
                    // "nobody swept it" — unknown — and a computed field is the most certain cell in
                    // the table. A dash already means "not applicable" and borrows no other meaning.
                    Label dash = new Label("—");
                    dash.setTextFill(Theme.mutedMark());
                    setGraphic(dash);
                    setTooltip(new Tooltip(verdict.sentence()
                        + "\n\nShown rather than left blank because blank means 'no absolute rule names"
                        + " this column', and that is weaker than the truth here: an expression field is"
                        + " writable by nobody, on any row, in any session."));
                    return;
                }
                setGraphic(Icons.writeDenied(13, Theme.badMark()));
                setTooltip(new Tooltip(verdict.sentence()
                    + "\n\nThis is the client write deny list, which is absolute: no session lifts it."
                    + " A field with no mark is not thereby writable — the row rules decide that, and"
                    + " only a write sweep measures them."));
            }
        });
        return ban;
    }

    /**
     * One field as the chosen caller, built from its OWN class rather than from the selection.
     *
     * <p>The two are the same thing today — the table holds the selected class's fields — and asking
     * the field is what keeps them the same thing. A cell that read the selection would draw the new
     * class's padlocks beside the old class's fields for however long the two were out of step, which
     * is the kind of wrong that is invisible because it is briefly right.
     *
     * <p>Recomputed per cell, not cached: it is two map lookups and a string, there are 67 fields in
     * the widest class in the model, and a cache here would be a second copy of the census to keep in
     * step with the server box, the caller box and the sweep that rewrites the file underneath.
     */
    /**
     * The statement a double-click writes for a class: the fields this caller may read, not just the id.
     *
     * <p>Built from the SAME per-field verdict the padlocks are drawn from, because a select that
     * named a field the row beside it shows shut would be the window contradicting itself in two
     * places at once.
     *
     * <p>A foreign key is written {@code name.id}, never bare. A bare FK does not fetch a key: it
     * fetches the target's whole display group, which on this schema is how a query asking for a
     * booking quietly returns somebody's special needs. The operator can still type the bare name --
     * and should, to see that -- but a statement this window WRITES will not reach for personal data
     * nobody named.
     *
     * <p>A class with nothing readable falls back to the id alone rather than to an empty select,
     * since a refusal is the very thing somebody double-clicking a shut class is probably after.
     */
    private String selectStatementFor(DomainClass owner) {
        List<String> names = readableSelectFields(owner);
        int all = owner.getFields().size();
        if (names.isEmpty()) {
            status.setText("No field of " + owner.getName() + " is readable as " + callerWord()
                           + ", so the id alone is written — run it to see the refusal.");
            return "select id from " + owner.getName() + tailFor(owner);
        }
        if (names.size() < all)
            status.setText(names.size() + " of " + all + " fields of " + owner.getName()
                           + " are readable as " + callerWord() + "; the rest are left out.");
        else
            status.setText("All " + all + " fields of " + owner.getName() + " are readable as "
                           + callerWord() + ".");
        return "select " + wrappedFieldList(names) + "\n  from " + owner.getName() + tailFor(owner);
    }

    /**
     * What follows the table name: the newest rows first, and never more than twenty of them.
     *
     * <p>Newest first because a bounded look at a table somebody is testing wants the rows most likely
     * to have been touched, and the first twenty by insertion order are the oldest rows in the system.
     *
     * <p>Guarded on the class actually having an id rather than assumed, because every class in this
     * model having one is a fact about today's model, not a rule — and ordering by a field that is not
     * there would turn a convenience into a statement that cannot run.
     */
    private static String tailFor(DomainClass owner) {
        for (DomainField field : owner.getFields())
            if ("id".equals(field.getName()))
                return " order by id desc limit 20";
        return " limit 20";
    }

    /** The caller as a sentence says it, so a status line reads as English and not as a slot name. */
    private String callerWord() {
        String caller = chosenCaller();
        return caller == null ? "a caller with no session" : caller;
    }

    /** Every field of the class this caller may read, written as a select names them. */
    private List<String> readableSelectFields(DomainClass owner) {
        String caller = chosenCaller();
        SweepCensus.Answer answer = census.get(keyFor(owner.getName(), caller));
        VisibilityDeclaration.Arm arm = censusArmFor(caller, answer);
        VisibilityMark.Mark classMark = VisibilityMark.of(
            declaration, owner.getName(), caller, arm, answer);
        boolean staff = arm == VisibilityDeclaration.Arm.BACK_OFFICE;
        List<String> names = new ArrayList<>();
        for (DomainField field : owner.getFields())
            if (readableInSelect(field, classMark, staff))
                names.add(field.getForeignClass() != null ? field.getName() + ".id" : field.getName());
        // THE ID FIRST, then alphabetical. The model hands its fields over in its own order, which is
        // neither the order they were declared in nor one a reader can predict, so a long select came
        // out looking shuffled and there was no way to tell at a glance whether a field was in it. The
        // id leads because it is the row's name: every other field is an attribute of whatever it
        // identifies. Case-insensitive, so a capitalised field would sort where somebody looks for it
        // rather than ahead of the whole lowercase alphabet.
        names.sort(Comparator.comparing((String name) -> name.equals("id") ? 0 : 1)
                       .thenComparing(String.CASE_INSENSITIVE_ORDER));
        return names;
    }

    /**
     * Whether a select this window writes may name the field.
     *
     * <p>The column deny is asked FIRST and separately, and that is the whole subtlety here. A denied
     * column is marked SHUT with a standing of NOT_JUDGED — rightly, since nothing measured it and the
     * row must not go red — and "unknown counts as readable", which is what keeps an unswept caller
     * from being told it can read nothing, would otherwise wave every denied column straight through.
     * Unknown and refused both wear NOT_JUDGED; only one of them is an absence of knowledge.
     */
    private static boolean readableInSelect(DomainField field, VisibilityMark.Mark classMark,
                                            boolean staff) {
        if (ColumnRules.of(field.getDomainClass().getSqlTableName(), field.getSqlColumnName())
                .refuses(staff))
            return false;
        if (classMark.access() == VisibilityMark.Access.OPEN)
            return true;
        // Nothing has judged this root for this caller, so it is not known to be shut, and a statement
        // that silently dropped every field on that basis would be answering a question nobody asked.
        return classMark.standing() == VisibilityMark.Standing.NOT_JUDGED;
    }

    /** The field list across as many lines as it takes, aligned under the one the select starts. */
    private static String wrappedFieldList(List<String> names) {
        StringBuilder all = new StringBuilder();
        int lineLength = "select ".length();
        for (int i = 0; i < names.size(); i++) {
            String piece = names.get(i) + (i == names.size() - 1 ? "" : ",");
            if (lineLength + piece.length() > 96 && i > 0) {
                all.append("\n       ");
                lineLength = 7;
            } else if (i > 0) {
                all.append(' ');
                lineLength++;
            }
            all.append(piece);
            lineLength += piece.length();
        }
        return all.toString();
    }

    /**
     * The mark of a class named by another class's foreign key, or null where the model has no such
     * class -- which the arrow column can hold, since it prints what the field declares.
     *
     * <p>A scan of 109 rather than a map: it runs once per drawn cell on a table of a few dozen, and
     * a map would be a second thing to keep in step with {@code allClasses} for no measurable gain.
     */
    private VisibilityMark.Mark markOfClassNamed(String name) {
        DomainClass found = classNamed(name);
        return found == null ? null : classMark(found);
    }

    private DomainClass classNamed(String name) {
        if (name == null || name.isEmpty() || allClasses == null)
            return null;
        for (DomainClass candidate : allClasses)
            if (name.equals(candidate.getName()))
                return candidate;
        return null;
    }

    /**
     * Whether a column is refused to the running caller BY ITS OWN RULE, with the class around it
     * readable — what paints a field name red in the editor.
     *
     * <p>The narrow question on purpose, and not {@code fieldMark}'s. A field's mark inherits its
     * class's, so "refused" there covers two situations that look alike and are not: a column denied
     * on a class the caller reads (bunnyApiKey on Organization — nothing else on the line says so),
     * and every field of a class the caller cannot read at all (whose name is already red beside
     * them). Painting both would bury the rare signal in the common one, so only the first is red.
     *
     * <p>Staff is the back-office arm and nothing else, as {@code fieldMark} has it: the server tests
     * the staff-only columns with isVerifiedBackoffice. The arm is read for the class the field
     * actually belongs to, which after a hop is not the statement's root.
     */
    private boolean refusedColumnToTheRunningCaller(String className, String fieldName) {
        return refusedColumnToCaller(className, fieldName, runningCallerName());
    }

    /** The same, about a named caller — see {@link #refusedToCaller} for why that is a distinct ask. */
    private boolean refusedColumnToCaller(String className, String fieldName, String caller) {
        DomainClass owner = classNamed(className);
        DomainField field = owner == null ? null : owner.getFieldSilently(fieldName);
        if (field == null || owner.getSqlTableName() == null || field.getSqlColumnName() == null)
            return false;
        SweepCensus.Answer answer = census.get(keyFor(className, caller));
        boolean staff = censusArmFor(caller, answer) == VisibilityDeclaration.Arm.BACK_OFFICE;
        return ColumnRules.of(owner.getSqlTableName(), field.getSqlColumnName()).refuses(staff);
    }

    private VisibilityMark.Mark fieldMark(DomainField field) {
        DomainClass owner = field.getDomainClass();
        String caller = chosenCaller();
        SweepCensus.Answer answer = census.get(keyFor(owner.getName(), caller));
        VisibilityDeclaration.Arm arm = censusArmFor(caller, answer);
        VisibilityMark.Mark classMark = VisibilityMark.of(
            declaration, owner.getName(), caller, arm, answer);
        // STAFF IS THE BACK-OFFICE ARM AND NOTHING ELSE, which is the server's own rule: the staff-only
        // columns are tested with isVerifiedBackoffice, never isEffectivelyBackoffice. With no caller
        // chosen there is no arm, so the padlock answers for a visitor -- the careful reading.
        return VisibilityMark.ofField(classMark, owner.getSqlTableName(), field.getSqlColumnName(),
                                      arm == VisibilityDeclaration.Arm.BACK_OFFICE);
    }

    /**
     * Every class and what was last recorded for it, on the clipboard as tab-separated text.
     *
     * <p>Two columns, so it pastes into a spreadsheet, and the FILTER is ignored: this is "the list",
     * and a Copy that silently handed over the eleven rows somebody had filtered to would be the same
     * trap as copying the wrong result tab.
     *
     * <p>It carries a provenance line, and that is not decoration. These are recorded answers, not live
     * ones; a column of counts pasted into a document with no host and no date is the stale-number
     * failure this panel's own note exists to prevent, one copy-paste further from the thing that
     * could have corrected it. Counts and outcome words only — no rows, nothing about any person —
     * which is the same thing the census file itself holds.
     */
    private void copyClassList() {
        List<DomainClass> all = DomainModelDescription.classes(KbsDataSource.ID);
        if (all.isEmpty()) {
            status.setText("No model is loaded, so there is no list to copy.");
            return;
        }
        StringBuilder text = new StringBuilder();
        text.append("# ").append(all.size()).append(" classes in the domain model");
        if (census.isEmpty())
            text.append(" — nothing recorded")
                .append(censusHost == null ? "" : " for " + censusHost)
                .append(", so the second column is empty.\n");
        else
            text.append(" — last recorded answers for ").append(censusHost)
                .append(", ").append(spread()).append(". A RECORD, not a live reading.\n");
        // FOLLOWS THE SELECTOR, and carries the verdict beside the number. A copied list that always
        // said "a caller with no session" while the panel was showing `fo` would be a file that
        // disagrees with the screen it came from -- and the number alone is the half of this panel
        // that was already copyable.
        String caller = chosenCaller();
        text.append("class\tread by ").append(caller == null ? VISITOR_ITEM : caller)
            .append("\tdeclared\tverdict\n");
        int recorded = 0;
        for (DomainClass domainClass : all) {
            String name = domainClass.getName();
            SweepCensus.Answer answer = census.get(keyFor(name, caller));
            if (answer != null)
                recorded++;
            VisibilityDeclaration.Entry entry = declaration.entryFor(name);
            // One newline-free line per class: the sentence wraps in a tooltip and would break a TSV.
            String verdict = VisibilityMark.of(declaration, name, caller,
                                               censusArmFor(caller, answer), answer)
                                           .sentence().replace('\n', ' ');
            text.append(name).append('\t')
                .append(answer == null ? "" : readAnswer(answer)).append('\t')
                .append(entry == null ? "" : entry.read().name().toLowerCase().replace('_', '-'))
                .append('\t').append(verdict).append('\n');
        }
        javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
        content.putString(text.toString());
        javafx.scene.input.Clipboard.getSystemClipboard().setContent(content);
        status.setText(all.size() + " classes copied, " + recorded + " with a recorded answer.");
    }

    /** The census key for what a caller with NO SESSION read of this root. */
    private static String anonymousKeyFor(String entity) {
        return SweepCensus.keyFor(EntitySweep.probeName(entity, true), SweepCensus.NOBODY);
    }

    /** What the selector shows for the one caller whose kind is established by construction. */
    // PACKAGE-PRIVATE, for WindowCheckSupport beside it: the checks find this selector by the one item
    // only it holds, and a literal copied into the check would make a reworded label read as a missing
    // control. Nothing outside this package sees it.
    static final String VISITOR_ITEM = "a caller with no session";

    /** The chosen caller, or null for the visitor — the shape both verdict methods are keyed on. */
    private String chosenCaller() {
        String chosen = censusCaller.getValue();
        return chosen == null || VISITOR_ITEM.equals(chosen) ? null : chosen;
    }

    /** The census key for one root as one caller, the visitor included. */
    private static String keyFor(String entity, String caller) {
        return caller == null ? anonymousKeyFor(entity)
               : SweepCensus.keyFor(EntitySweep.probeName(entity, false), caller);
    }

    /**
     * The callers this census actually holds, plus the visitor, keeping whatever was chosen if it is
     * still one of them.
     *
     * <p>Rebuilt on every census change rather than once at startup: the slots are whatever somebody
     * swept as on that host, so switching host can retire a caller entirely. A selection left pointing
     * at a slot the new census never saw would mark all 137 rows "nothing recorded", which looks
     * exactly like a host nobody has swept.
     */
    private void syncCensusCallers() {
        List<String> items = new java.util.ArrayList<>();
        items.add(VISITOR_ITEM);
        java.util.TreeSet<String> slots = new java.util.TreeSet<>();
        for (String key : census.keySet())
            if (SweepCensus.askedBySomebody(key))
                slots.add(SweepCensus.callerOf(key));
        // THE CALLER THIS WINDOW IS SIGNED IN AS IS ALWAYS ONE OF THEM, swept or not. Built from the
        // census alone, this list held exactly one name on a host nobody had swept -- the visitor -- so
        // the selector could not point at the person actually signed in, and the panel judged a
        // back-office session by the anonymous tier: 57 of 109 classes red on production, while the
        // editor beside it (which asks the session picker) coloured none of them. A panel that cannot
        // name the caller it is for says the wrong thing about every row, and says it in red.
        //
        // Asked through runningCallerName, the SAME question the editor's red asks, so the two cannot
        // give different answers about who this window is.
        String signedIn = runningCallerName();
        if (signedIn != null)
            slots.add(signedIn);
        items.addAll(slots);
        String was = censusCaller.getValue();
        censusCallerSetByCode = true;
        try {
            censusCaller.getItems().setAll(items);
            censusCaller.setValue(was != null && items.contains(was) ? was : VISITOR_ITEM);
        } finally {
            censusCallerSetByCode = false;
        }
        followCensusCallerWanted();
        sayCensusLegend();
    }

    /**
     * The census caller the session picker is on: the slot switched to, or the visitor for anonymous.
     * Null once somebody picks a census caller by hand, until the next session switch.
     *
     * <p>KEPT rather than applied once, and re-applied on every census reload, because the census that
     * holds that caller is often not loaded when the switch happens. At startup the picker restores the
     * last session before the Domain panel even exists, and the census for its host is read later still;
     * switching to a slot on another server reloads the census for that host. Applied once, the match
     * was spent against an empty census and a later reload put the visitor back. A slot this census never
     * swept as matches nothing, and the selection stays where it was rather than falling to the visitor
     * -- "nothing recorded" on every row would read as a host nobody has swept.
     */
    private String censusCallerWanted;

    /**
     * Records which census caller to follow when the window moves from one caller to another, and says
     * whether it did move.
     *
     * <p>Compared by name and kind, not by equals: refreshing the list re-creates every Caller (with a
     * fresher slot) and puts the same person back, which is not a switch -- and treating it as one would
     * undo a census choice somebody made by hand each time the list drops down.
     */
    private boolean noteCallerSwitch(Caller from, Caller to) {
        boolean switched = from == null || from.kind() != to.kind() || !from.name().equals(to.name());
        if (switched)
            censusCallerWanted = to.anonymous() ? VISITOR_ITEM : to.name();
        return switched;
    }

    /** True while the code itself changes the census selector, so the listener does not take it for a hand pick. */
    private boolean censusCallerSetByCode;

    /** Moves the census selector to the caller the session picker is on, if this census holds them. */
    private void followCensusCallerWanted() {
        String wanted = censusCallerWanted;
        if (wanted != null && censusCaller.getItems().contains(wanted) && !wanted.equals(censusCaller.getValue())) {
            censusCallerSetByCode = true;
            try {
                censusCaller.setValue(wanted);
            } finally {
                censusCallerSetByCode = false;
            }
        }
    }

    /**
     * How much of the list the chosen caller is judged on — the number, not a reassurance.
     *
     * <p>It exists because the honest answer is uncomfortable: pick a signed-in caller and 104 of 137
     * rows show the "not judged" mark, because {@code clientVerdictFor} covers the {@code none}/{@code
     * server} tier and nothing else. Unexplained that reads as the panel being broken. Said as a count
     * it is the size of the unjudged matrix, which is a thing worth knowing and was previously only a
     * sentence in a javadoc.
     *
     * <p>Counted by ASKING the declaration rather than by restating its rule here. The two unjudged
     * verdicts do not depend on what was measured, so a verdict taken with {@code answered = true} is
     * the right question — and this cannot drift from what the cells draw, which is the point.
     */
    private void sayCensusLegend() {
        if (censusLegend == null)
            return;
        String caller = chosenCaller();
        SweepCensus.RecordedArm recorded = caller == null ? null : censusArms.get(caller);
        VisibilityDeclaration.Arm arm =
            recorded == null ? null : VisibilityDeclaration.Arm.ofCode(recorded.code());
        // THE SAME FALLBACK THE CELLS TAKE, or this sentence would count a narrower matrix than the
        // column under it draws -- and the number is the one thing here nobody re-reads.
        VisibilityDeclaration.Arm proved = arm != null ? null : provedArm(caller);
        if (proved != null)
            arm = proved;
        List<DomainClass> all = DomainModelDescription.classes(KbsDataSource.ID);
        int judged = 0, undeclared = 0, predateTheArm = 0;
        for (DomainClass domainClass : all) {
            String name = domainClass.getName();
            // COUNTED AT THE ARM, not row by row, because the sentence under this number explains WHICH
            // TIERS are left out -- `reviewed` and `super` -- and that is a fact about the declaration
            // and the arm, not about how much has been measured. Counting only rows with a usable answer
            // made the number the size of the census and left the sentence beside it saying something
            // else: 34 of 137, "the rest are reviewed and super", when the rest were 103 roots nobody
            // had swept. Not measured and not judged are different states and the column draws them
            // differently; the legend must not fold one into the other.
            boolean decided = caller == null
                ? switch (declaration.verdictFor(name, true)) {
                      case NOT_JUDGED, UNDECLARED -> false;
                      default -> true;
                  }
                : declaration.judgesClients(name, arm);
            if (decided)
                judged++;
            if (declaration.entryFor(name) == null)
                undeclared++;
            // THE ONE WAY THIS NUMBER CAN OVER-CLAIM, said rather than quietly absorbed: an answer older
            // than the arm is judged on the narrower tier (SweepCensus.armApplies), so its cell can show
            // `?` under a legend that counted it. Only a slot that was repointed produces any.
            SweepCensus.Answer answer = census.get(keyFor(name, caller));
            if (decided && answer != null && recorded != null && !SweepCensus.armApplies(recorded, answer))
                predateTheArm++;
        }
        StringBuilder said = new StringBuilder();
        said.append(judged).append(" of ").append(all.size()).append(" judged for ")
            .append(caller == null ? VISITOR_ITEM : caller)
            .append(caller == null || arm == null ? "" : " (" + arm.code() + ")").append(". ");
        said.append(caller == null
            ? "The rest are declared `reviewed`: their own read rule governs them and this does not"
              + " second-guess it."
            : arm == null
              ? "This census recorded no arm for " + caller + ", so only `none` and `server` — the tier"
                + " that needs no audience to be established — are decided here. Re-record a sweep to"
                + " judge the rest."
              : "The rest are `reviewed`, whose own rule governs them, and `super`, which a back-office"
                + " token does not settle either way.");
        // WHERE THE ARM CAME FROM, because the two are not the same claim. A recorded arm was proved by
        // a run that also measured something; this one was proved by the token in this window and has
        // measured nothing, so every mark beside it is an expectation and the number above says how
        // many roots that reaches.
        if (proved != null)
            said.append("  That arm is proved by this window's own session rather than by a sweep, so"
                        + " these marks are what the declaration EXPECTS of it")
                .append(census.isEmpty()
                        ? " — nothing has been swept here, so nothing is compared with it."
                        : " where no answer was recorded.");
        if (predateTheArm > 0)
            said.append("  ").append(predateTheArm)
                .append(predateTheArm == 1 ? " answer was" : " answers were")
                .append(" recorded before that arm was proved, so ")
                .append(predateTheArm == 1 ? "it falls" : "they fall")
                .append(" back to the tier that needs none — re-record to judge ")
                .append(predateTheArm == 1 ? "it." : "them.");
        if (undeclared > 0)
            said.append("  ").append(undeclared)
                .append(" have no row at all, which is the one finding a sweep refuses on.");
        censusLegend.setText(said.toString());
    }

    /**
     * One recorded answer, in words rather than in the census's own spelling.
     *
     * <p>The file writes {@code refused:no_session} because a census is compared character by character
     * and a root moving between the two refusals is a change somebody must see. A reader does not want
     * that spelling, and does want the distinction, so it is translated here rather than flattened: a
     * root the deny list covers is denied to EVERY caller, and one the policy turns away answers a
     * signed-in one. Same two words in the file, opposite meanings on screen.
     */
    /**
     * Whether a refusal is the READ TIER turning that caller away — the one thing the selector above the
     * class list already states, and so the one refusal whose words the column can drop.
     *
     * <p>Spelled from the census's own vocabulary rather than from a list of tiers, because a tier added
     * to the server would otherwise keep its words until somebody noticed. {@code refused:no_session} is
     * the anonymous tier under its older name, from before the tiers were named at all.
     */
    private static boolean refusedByTheTier(SweepCensus.Answer answer) {
        if (answer == null || answer.answered())
            return false;
        String outcome = answer.outcome();
        return outcome != null
               && ("refused:no_session".equals(outcome)
                   || (outcome.startsWith("refused:") && outcome.endsWith("_tier")));
    }

    private static String readAnswer(SweepCensus.Answer answer) {
        if (answer == null)
            return "—";
        if (answer.answered())
            return String.format("%,d", answer.count());
        String outcome = answer.outcome();
        if (SweepCensus.ABSENT.equals(outcome))
            return "absent";
        if (!outcome.startsWith("refused"))
            return outcome;
        // A word this build does not know is shown as it was written. A census from a later version of
        // this tool must still read here, which is the same rule its loader follows.
        return switch (outcome) {
            case "refused:no_session" -> "refused: no session";
            case "refused:client_read_denied" -> "denied";
            case "refused:uncheckable" -> "refused: uncheckable";
            case "refused" -> "refused";
            default -> outcome.replace("refused:", "refused: ").replace('_', ' ');
        };
    }

    /**
     * Every caller's recorded answer for one root, each with its own age.
     *
     * <p><b>Per answer and not per file</b>, which is not a detail: {@code record()} MERGES, so a
     * {@code --anonymous-only} run rewrites the signed-out half and leaves the signed-in half at
     * whatever date it was taken. A single "recorded on" line over the panel would therefore be wrong
     * for every row the last run did not ask, and wrong in the direction that matters — presenting an
     * older number as current is the whole failure this column could introduce.
     */
    private javafx.scene.control.Tooltip tooltipFor(String entity, VisibilityMark.Mark mark) {
        // THE SENTENCE FIRST, and present even with no census at all -- which is why this no longer
        // returns null for an empty one. The declaration is a fact of this build; "expected closed,
        // nothing has measured it here" is exactly what a grey padlock means, and a tooltip that said
        // nothing left the only unexplained thing on screen unexplained.
        String verdict = mark == null ? "" : mark.sentence();
        if (census.isEmpty())
            return verdict.isEmpty() ? null : new Tooltip(verdict);
        List<String> lines = new java.util.ArrayList<>();
        census.forEach((key, answer) -> {
            String probe = key.substring(0, Math.max(key.lastIndexOf('|'), 0));
            if (!entity.equals(EntitySweep.entityOf(probe)))
                return;
            String who = SweepCensus.askedBySomebody(key)
                ? "as " + SweepCensus.callerOf(key) : "with no session";
            lines.add(who + ": " + readAnswer(answer) + "   (" + age(answer.recordedAtMillis()) + ")");
        });
        if (lines.isEmpty())
            return new Tooltip(verdict + "\n\n" + entity + " — no sweep has recorded this root on "
                               + (censusHost == null ? "this host" : censusHost) + ".");
        return new Tooltip(verdict + "\n\n" + entity + " — last recorded on "
                           + (censusHost == null ? "this host" : censusHost) + ":\n  "
                           + String.join("\n  ", lines)
                           + "\n\nA record, not a live reading. The Sweep panel asks again.");
    }

    /** How long ago, in the roughest unit that is still true. */
    private static String age(long millis) {
        if (millis <= 0)
            return "date not recorded";
        long ago = System.currentTimeMillis() - millis;
        if (ago < 0)
            return "recorded in the future — check this machine's clock";
        long minutes = ago / 60000, hours = minutes / 60, days = hours / 24;
        if (days > 0)
            return days + (days == 1 ? " day ago" : " days ago");
        if (hours > 0)
            return hours + (hours == 1 ? " hour ago" : " hours ago");
        if (minutes > 0)
            return minutes + (minutes == 1 ? " minute ago" : " minutes ago");
        return "just now";
    }

    /**
     * Reloads the census when the header names a different host, and says what is there.
     *
     * <p>Keyed on the host rather than reloading each time, because the editor fires on every keystroke:
     * typing one server name would otherwise be a dozen reads of a file, and the answer cannot change
     * between two letters of the same name.
     */
    private void refreshCensus() {
        ServerEndpoint endpoint = windowServer();
        String host = endpoint == null ? null : ServerEndpoint.hostLabel(endpoint.describe());
        if (java.util.Objects.equals(host, censusHost) && !census.isEmpty())
            return;
        censusHost = host;
        census.clear();
        censusArms.clear();
        String note;
        if (host == null || host.isBlank())
            note = "Name a server above to see what a sweep last recorded for it.";
        else {
            try {
                SweepCensus file = new SweepCensus(Path.of("conf"), host);
                census.putAll(file.load());
                file.armsOf().forEach((slot, recorded) -> {
                    if (VisibilityDeclaration.Arm.ofCode(recorded.code()) != null)
                        censusArms.put(slot, recorded);
                });
            } catch (Exception e) {
                // Said, not swallowed. A census that cannot be read is not a census that is empty, and
                // the two look identical in a column of dashes -- a symbolic link at that path is
                // refused by name, and this is where an operator finds out why the numbers went away.
                note = "The census for " + host + " could not be read: " + e.getMessage();
                census.clear();
                censusArms.clear();
                sayCensus(note);
                return;
            }
            note = census.isEmpty()
                ? "No sweep has been recorded for " + host + " yet, so the column is empty. Run one from"
                  + " the Sweep panel, or `kbs sweep --record`."
                : census.size() + " answers recorded for " + host + ", " + spread()
                  + ". These are the LAST RECORDED answers, not live readings — the column says what"
                  + " the caller chosen beside it read when somebody last swept.";
        }
        sayCensus(note);
    }

    /** Puts the note on screen and repaints the column that goes with it. */
    private void sayCensus(String note) {
        if (censusNote != null)
            censusNote.setText(note);
        // BEFORE the refresh, because the cells read the chosen caller: a selection that the new
        // census cannot honour has to be corrected first, or one repaint draws every row against a
        // caller this host was never swept as.
        syncCensusCallers();
        // The cells are built from the map, so a reload has to make them redraw — and when "only
        // readable" is ticked the map also decides WHICH rows belong, because a mark reads the census
        // for its arm and its standing. So the filter is re-applied and not merely repainted.
        //
        // This was a bare refresh(), on the reasoning that the filter owns what is in the list and
        // repopulating here would undo what somebody had typed. That reasoning survives: the call
        // below re-reads the box, so the text is safe, but repopulating ALSO drops the selection and
        // with it the field table — which is why it is guarded rather than unconditional.
        //
        // Unticked, a census cannot change what belongs: the name filter is the whole predicate. It is
        // only with the box ticked that a reload can move a class across the readable line, and then
        // leaving it on screen, or missing, with fresh ink either way, is the thing to avoid.
        if (onlyReadable != null && onlyReadable.isSelected())
            applyClassFilter();
        classes.refresh();
        // The field padlocks read the same census through the same class, so they go stale on the same
        // events: switching host is the one that matters, since it replaces every recorded answer.
        fields.refresh();
        // The statement pane reads the same census, and it is the one place that would otherwise go
        // on showing the answers of whatever was loaded when its text was last touched.
        repaintStatementColours();
    }

    /**
     * Re-draws both editors in the colours of the caller now connected.
     *
     * <p>Guarded on the text being non-empty: refreshColours hands the document back to the model,
     * which costs a caret position, and doing that to an empty preview on every census reload is
     * churn for nothing.
     */
    private void repaintStatementColours() {
        for (DqlEditor editor : new DqlEditor[]{statementBox, probePreview}) {
            String text = editor.getText();
            if (text != null && !text.isEmpty())
                editor.refreshColours();
        }
    }

    /**
     * When the recorded answers were taken — oldest and newest, never one date.
     *
     * <p>Because {@code record()} merges, a census routinely holds answers from several runs: a
     * {@code --anonymous-only} sweep updates half of it and leaves the rest where it was. One date over
     * the lot would be a claim about rows it does not describe.
     */
    private String spread() {
        return spreadOf(census);
    }

    /**
     * Folds the model browser away, and remembers how wide it was.
     *
     * <h3>Removed from the SplitPane, not shrunk to nothing</h3>
     *
     * <p>Dragging the divider to the edge leaves a pane that is still there: it keeps a minimum width, it
     * takes a divider's worth of space, and it comes back under the mouse when somebody meant to select
     * text. Taking it out of the items is the only way it is really gone, and putting it back at the
     * remembered position is why the width survives the round trip — a browser that reopened at a third
     * of the window every time would be a worse offer than one that did not close.
     *
     * <p>The divider is restored on the NEXT pulse rather than immediately, because a SplitPane has not
     * laid out the item it was just handed and discards a position set against the old arrangement.
     */
    private void wireRememberedLayout(SplitPane root, javafx.scene.Node browser, SplitPane answerSplit) {
        browserWidth = layout.browserWidth();
        // Which view the panel opens on, before it is shown, so it never appears holding the wrong one.
        openPanel = layout.panel();
        panelHolder.setCenter(panelFor(openPanel));
        // After the restore, never before: selecting a tab IS a change of panel here.
        followScopeTab();
        followSweepTab();
        double rememberedEditorHeight = layout.editorHeight();
        double rememberedClassesHeight = layout.classesHeight();
        showBrowser(root, browser, layout.browserShowing());
        Platform.runLater(() -> {
            if (root.getItems().contains(browser))
                root.setDividerPositions(browserWidth);
            // Set after the first layout pass, for the reason the browser's is: a SplitPane ignores a
            // divider position given before it knows its own height. The browser's own bar is set even
            // when the browser is folded away -- the node tree is intact inside the removed pane, so the
            // position is there waiting when it is shown again.
            answerSplit.setDividerPositions(rememberedEditorHeight);
            browserSplit.setDividerPositions(rememberedClassesHeight);
        });
        // Two ways in and one way out, both ending in the same call: the tool button switches the panel,
        // and the panel's own button only ever closes it.
        domainTool.setOnAction(event -> chooseTool(root, answerSplit, "domain"));
        // ONE button for two tabs, and it must carry the tab that is open -- not PANEL_PROBES. The
        // click is a toggle: chooseTool closes the panel when the name it is given is already showing,
        // so a hard-coded "probes" would switch the Write tab away instead of closing, and the button
        // would never close the view it was pointing at.
        probesTool.setOnAction(event -> chooseTool(root, answerSplit, openScopeTab));
        sweepTool.setOnAction(event -> chooseTool(root, answerSplit, openSweepTab));
        historyTool.setOnAction(event -> chooseTool(root, answerSplit, PANEL_HISTORY));
        savedTool.setOnAction(event -> chooseTool(root, answerSplit, PANEL_SAVED));
        endpointsTool.setOnAction(event -> chooseTool(root, answerSplit, PANEL_ENDPOINTS));
        routesTool.setOnAction(event -> chooseTool(root, answerSplit, PANEL_ROUTES));
        settingsTool.setOnAction(event -> chooseTool(root, answerSplit, PANEL_SETTINGS));
        hideBrowser.setOnAction(event ->
            setBrowserShowing(root, browser, answerSplit, layout, false));
        // The width is only known while the browser is open, and the operator drags it long after the
        // last toggle -- so the way out is the other moment worth writing it down. The bar between the
        // editor and the answer is dragged on the same kind of whim and is saved at the same two moments.
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDING, event -> {
            boolean showing = root.getItems().contains(browser);
            layout.save(showing, showing ? root.getDividerPositions()[0] : browserWidth,
                        dividerOf(answerSplit, WindowLayout.DEFAULT_EDITOR_HEIGHT),
                        dividerOf(browserSplit, WindowLayout.DEFAULT_CLASSES_HEIGHT));
        });
    }

    /**
     * One row of the "as" picker: what kind of caller it is, then what the converter calls it.
     *
     * <p>The TEXT still comes from the converter rather than being spelled again here, so the picker has
     * one description of a caller and not two that can drift. Only the icon is this method's own.
     *
     * <p>A new icon per cell, never a shared one: a JavaFX node has a single parent, so handing the same
     * graphic to two cells silently moves it from the first to the second — the row you are not looking
     * at loses its icon.
     */
    /**
     * "  (staging)" for a slot that belongs to a server this window is not the one talking to.
     *
     * <p>MARKED RATHER THAN HIDDEN, which is this picker's rule for every row that is unusual --
     * "(expired)" and "(terminal's)" are the other two, and a slot minted elsewhere is the third case
     * of the same thing. Hiding was the other option, and it is worse: this list is also how an
     * operator sees what is cached, so a staging session that vanished the moment production
     * connected reads as expired or lost, and the answer to that is to sign in to staging again --
     * which is the opposite of helpful. The slot is perfectly valid; it is THIS PROCESS that is held
     * to one server.
     *
     * <p>ONLY ONCE THE BUS IS CONNECTED, not against whatever the header currently says. The header
     * is typed into, so marking against it would make rows flicker between states mid-keystroke, and
     * before a connection a slot on another server is not unusable at all -- signing in to it is
     * exactly what the picker is for. A pinned endpoint is the one moment the row genuinely cannot be
     * asked as, which is the moment worth a word.
     *
     * <p>The ENVIRONMENT's word when the environments differ, which is the case worth naming and the
     * one Bruno hit (production connected, a staging slot still listed). Two hosts in the SAME
     * environment get "another server" instead: "(PRODUCTION)" on a row while connected to a
     * different production host would be true of the slot and useless about the difference.
     *
     * <p>Without it, a slot elsewhere was indistinguishable from a usable one -- Slot.describe() is
     * name, username, and nothing about the host -- so the only way to find out was to select the row
     * and read the window title, which is itself truncated at "open a second...". Reported by Bruno,
     * 2026-12-16.
     */
    private String elsewhereMark(Caller caller) {
        ServerEndpoint held = ClientRuntime.pinnedEndpoint();
        if (held == null || caller.identity() == null || caller.identity().server() == null)
            return "";
        ServerEndpoint slotServer = ServerEndpoint.parse(caller.identity().server());
        if (slotServer == null || held.equals(slotServer))
            return "";
        ServerEnvironment there = ServerEnvironment.of(caller.identity().server());
        String word = there == ServerEnvironment.of(held.describe()) ? "" : there.label();
        return "  (" + (word.isEmpty() ? "another server" : word) + ")";
    }

    private ListCell<Caller> callerCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Caller caller, boolean empty) {
                super.updateItem(caller, empty);
                if (empty || caller == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                setText(slotPicker.getConverter().toString(caller));
                setGraphic(switch (caller.kind()) {
                    case SLOT -> caller.live() ? Icons.userLive(14) : Icons.userExpired(14);
                    case ANONYMOUS -> Icons.anonymous(14);
                    case SIGN_IN -> Icons.signIn(14);
                });
            }
        };
    }

    /**
     * What the Settings view says about the anonymous-rows speed bump.
     *
     * <p>Separate from the control so it can be read without a toolkit. The state it describes can only
     * be reached in a running window by confirming a real anonymous read, which this tool is not allowed
     * to do against a live server — so the words, which are the part that can be wrong in a way that
     * matters, are checked here instead of being taken on trust.
     *
     * <p>Both sentences name the condition rather than the setting: "a read with NO session" is what the
     * operator is deciding about, and "each window" is the part that makes it a speed bump rather than a
     * preference.
     */
    static String anonymousRowsDescription(boolean allowed) {
        return allowed
            ? "Rows from a read with NO session are being shown in this window."
            : "Rows from a read with NO session are not shown until you confirm it, each window.";
    }

    /**
     * An {@link Alert} that matches the window it interrupts.
     *
     * <p>A Dialog builds its own Scene, so nothing the main window's stylesheet does reaches it -- a dark
     * window asked its questions in a white box.
     *
     * <p>Dressed on SHOWING, though not for the reason that first went in here. The comment used to say
     * a Dialog creates its scene lazily and that showing was the first moment it certainly existed;
     * probing it says otherwise -- on JavaFX 25 the scene is already there immediately after the
     * constructor. The hook stays because it costs nothing and does not depend on that being true, but
     * the stated reason was wrong and a wrong reason outlives the line it explains.
     */
    static Alert themedAlert(Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setOnShowing(event -> Theme.applyOnce(alert.getDialogPane().getScene()));
        return alert;
    }

    /** The window's name: who it asks as, then what it is. */
    private static String titleFor(String caller) {
        return caller == null || caller.isBlank() ? WINDOW_TITLE : caller + " — " + WINDOW_TITLE;
    }

    /**
     * Dresses the status line for what it is currently saying: a refusal as a filled badge, anything else
     * as ordinary text.
     *
     * <p>ONE place, called from the text listener and from a theme flip, because the two used to spell
     * the same conditional separately and a change to one was a change to half of it.
     *
     * <p>{@code setStyle("")} for the ordinary case rather than a colour, so plain text follows the
     * control theme instead of being pinned to whatever shade happens to match today.
     */
    private void styleStatus() {
        String text = status.getText();
        // The radius is not decoration: a hard-cornered fill in a bar of plain text reads as a
        // rendering fault. The padding it needs is set once on the label, where swapping this string
        // cannot move the text.
        String badge = " -fx-text-fill: " + Theme.problemInk() + "; -fx-background-radius: 3;";
        if (text != null && isProblem(text))
            status.setStyle("-fx-background-color: " + Theme.problemBackground() + ";" + badge);
        else if (text != null && text.startsWith(SUCCESS_MARK))
            status.setStyle("-fx-background-color: " + Theme.successBackground() + ";" + badge);
        else
            status.setStyle("");
    }

    /**
     * Puts the spinner beside the status line, or takes it away, and turns the animation on and off with it.
     *
     * <p>The animation is STOPPED and not merely hidden. An indefinite transition goes on being
     * interpolated every pulse for as long as it is playing, whether or not anything is looking at it, so
     * a spinner left playing under a finished result is a window that never goes idle. Rotation is put
     * back to zero on the way out, because {@code stop()} leaves the node at whatever angle it had
     * reached and the next run would start from there — invisible, but it makes the node's state depend
     * on how long the last run took, which is the kind of thing a check cannot pin.
     *
     * <p>Nothing guards against being asked twice, and that was measured rather than assumed. Every
     * progress line in a batch re-describes its tab, so this is called once per statement with the same
     * answer — and {@code play()} on a RUNNING animation is a no-op in JavaFX, where {@code
     * playFromStart()} is the one that would jerk the arc back to the top. A guard written here for that
     * was deleted when a deletion probe showed it changed nothing: a guard that cannot fail its own case
     * is weight the next reader has to understand before they can ignore it.
     */
    private void spinStatus(boolean spinning) {
        status.setGraphic(spinning ? statusSpinner : null);
        if (spinning)
            statusSpin.play();
        else {
            statusSpin.stop();
            statusSpinner.setRotate(0);
        }
    }

    /**
     * Asks whether anything the bar is currently describing is still happening.
     *
     * <p>ONE place, called wherever the bar's text can change — a description, an ending, a tab switch —
     * rather than a {@code spinStatus(true)} written beside each of the five runs that start one. The
     * spinner is then a function of state and not of the order in which things were remembered, which is
     * what the "Running 3 of 3…" bug taught this bar about writing to it from the call site.
     */
    private void syncStatusSpinner() {
        ResultView view = currentView();
        spinStatus(windowOperationRunning || (view != null && view.running));
    }

    /**
     * Names a tab that has a run IN FLIGHT and says so in the bar — the mirror of {@link #settled}.
     *
     * <p>The two existed as a {@code retitle} and a {@code describe} written next to each other at five
     * call sites, which is exactly as reliable as remembering to write both. Here the tab's title, its
     * description and the fact that it is running are one statement, so a sixth run cannot arrive
     * spinning and never stop, or stop and never have spun.
     */
    private void running(ResultView view, String caller, String what, String message) {
        view.showRunning(true);
        retitle(view, caller, what);
        describe(view, message);
    }

    /**
     * Says what a RESULT is: on its own tab, and in the bar when that tab is the one in front.
     *
     * <p>The only way a tab's description is set. Everything else written to the bar — progress through
     * a batch is the exception that proves it, because that IS about a particular result — is a passing
     * remark about the window, and a passing remark that outlives the moment is how a bar ends up
     * describing a run that finished minutes ago.
     */
    private void describe(ResultView view, String message) {
        view.message = message;
        if (view == currentView()) {
            status.setText(message);
            syncStatusSpinner();
        }
    }

    /** Re-reads the caret and says where it is. The wording is StatementBlocks', so it can be checked. */
    private void showCaretPosition() {
        caretPosition.setText(
            StatementBlocks.caretDescription(statementBox.getText(), statementBox.caretOffset()));
    }

    /** Whether a status message reports a problem, by the mark every one of them already carries. */
    private static boolean isProblem(String message) {
        return message != null && message.startsWith(PROBLEM_MARK);
    }

    /** Where a bar is, or the given default before that pane has ever been laid out. */
    private static double dividerOf(SplitPane split, double fallback) {
        if (split == null)
            return fallback;
        double[] dividers = split.getDividerPositions();
        return dividers.length == 0 ? fallback : dividers[0];
    }


    /**
     * Opens or closes the panel and writes the arrangement down, or does nothing if it is already that way.
     *
     * <p>The width is read BEFORE the panel goes, because a pane that is no longer in the SplitPane has no
     * divider to ask -- which is the whole reason {@code browserWidth} is a field rather than something
     * looked up when needed.
     */
    private void setBrowserShowing(SplitPane root, javafx.scene.Node browser, SplitPane answerSplit,
                                   WindowLayout layout, boolean showing) {
        if (root.getItems().contains(browser) == showing)
            return;
        if (!showing)
            browserWidth = root.getDividerPositions()[0];
        showBrowser(root, browser, showing);
        layout.save(showing, browserWidth, dividerOf(answerSplit, WindowLayout.DEFAULT_EDITOR_HEIGHT),
                    dividerOf(browserSplit, WindowLayout.DEFAULT_CLASSES_HEIGHT));
    }

    /** Shows or folds the browser, keeping the tool button's own state in step with what is on screen. */
    private void showBrowser(SplitPane root, javafx.scene.Node browser, boolean showing) {
        if (showing && !root.getItems().contains(browser)) {
            root.getItems().add(0, browser);
            Platform.runLater(() -> root.setDividerPositions(browserWidth));
        } else if (!showing) {
            root.getItems().remove(browser);
        }
        syncTools(showing);
    }

    /**
     * The Settings view: what the window itself does, as opposed to what the database holds.
     *
     * <p>One setting tonight. The shape is a labelled column so the second and third arrive as more rows
     * rather than as a redesign.
     */
    private javafx.scene.Node buildSettingsPanel() {
        CheckBox dark = new CheckBox("Dark mode");
        // BOUND, not read once. This view is built before the remembered theme has been read, so
        // setSelected(Theme.DARK.get()) copied the default false and nothing ever corrected it: the
        // window came back dark with the box unticked, each disagreeing about a fact they both show.
        // A binding has no such moment -- the box is a VIEW of the property, in both directions.
        dark.selectedProperty().bindBidirectional(Theme.DARK);

        Spinner<Integer> font = new Spinner<>(WindowLayout.MIN_EDITOR_FONT_SIZE,
            WindowLayout.MAX_EDITOR_FONT_SIZE, layout.editorFontSize());
        font.setPrefWidth(80);
        font.valueProperty().addListener((o, was, points) -> {
            statementBox.setFontSize(points);
            probePreview.setFontSize(points);
            // Every result tab's statement too: they are the same control, and a strip left at the old
            // size next to a resized pad is the kind of thing nobody reports and everybody squints at.
            for (javafx.scene.control.Tab each : results.getTabs())
                if (each.getUserData() instanceof ResultView view)
                    view.setStatementFontSize(points);
            // And the history rows, which are the same control again. refresh() is what re-enters
            // updateItem: a setAll of value-equal records would not, records being equal by value.
            historyList.refresh();
            savedList.refresh();
            classHistoryList.refresh();
            classSavedList.refresh();
            layout.saveEditorFontSize(points);
        });

        Spinner<Integer> timeout = new Spinner<>(WindowLayout.MIN_TIMEOUT_SECONDS,
            WindowLayout.MAX_TIMEOUT_SECONDS, layout.statementTimeoutSeconds());
        timeout.setPrefWidth(80);
        timeout.valueProperty().addListener((o, was, seconds) -> {
            timeoutMillis = seconds * 1000L;
            layout.saveStatementTimeoutSeconds(seconds);
        });

        Spinner<Integer> historyKept = new Spinner<>(WindowLayout.MIN_HISTORY_LIMIT,
            WindowLayout.MAX_HISTORY_LIMIT, layout.statementHistoryLimit());
        historyKept.setPrefWidth(80);
        historyKept.valueProperty().addListener((o, was, entries) -> {
            layout.saveStatementHistoryLimit(entries);
            // TRIMMED NOW, not at the next run. Lowering the limit is how somebody says "keep less of
            // this", and the values in the rows past the new limit are the whole reason they would.
            if (was != null && entries < was)
                statementHistory.trim(entries);
            refreshHistory();
        });

        settingsNote = new Label("Applies at once, and is remembered for the next time this window opens.");
        settingsNote.setWrapText(true);
        settingsNote.setMinHeight(Region.USE_PREF_SIZE);

        VBox box = new VBox(10, dark, labelled("Editor font size", font),
            labelled("Statement timeout (s)", timeout),
            labelled("Statements kept in History", historyKept), settingsNote,
            new javafx.scene.control.Separator(), buildAnonymousRowsSetting(),
            new javafx.scene.control.Separator(), buildRememberedSetting(),
            new javafx.scene.control.Separator(), buildRerunSetting());
        box.setPadding(new Insets(10));
        box.setMinWidth(0);
        return box;
    }

    /** One setting on a row: what it is, then the control that sets it. */
    private HBox labelled(String what, javafx.scene.Node control) {
        Label name = new Label(what);
        name.setMinWidth(Region.USE_PREF_SIZE);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox row = new HBox(8, name, gap, control);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /**
     * The anonymous-rows speed bump: what it is doing, and a way to put it BACK.
     *
     * <h3>Why there is no way to turn it on here</h3>
     *
     * <p>Showing rows from a read with no session is confirmed in a dialog that names the row count --
     * "40 rows came back to a caller with NO session. Show them?" -- because the count is usually the
     * whole finding, and a question asked about forty actual rows is a different question from a
     * checkbox ticked weeks earlier. A settings control that could ARM it would move the decision away
     * from the moment and make it survive restarts, which is exactly what the terminal's
     * {@code --confirm-personal-data} refuses to do: it lasts one session and says so in a warning.
     *
     * <p>So this is deliberately one-way. Revoking is always safe -- it only puts the question back --
     * and it is the half nobody could do before: once answered, the window stayed answered with nothing
     * on screen to say so, which is the worse half of the arrangement.
     */
    private javafx.scene.Node buildAnonymousRowsSetting() {
        Label state = new Label();
        state.setWrapText(true);
        state.setMinHeight(Region.USE_PREF_SIZE);
        Button revoke = new Button("Ask me again");
        revoke.setOnAction(event -> anonymousRowsAllowed.set(false));
        Runnable show = () -> {
            boolean allowed = anonymousRowsAllowed.get();
            state.setText(anonymousRowsDescription(allowed));
            revoke.setDisable(!allowed);
        };
        show.run();
        anonymousRowsAllowed.addListener((o, was, is) -> show.run());
        anonymousRowsState = state;
        VBox box = new VBox(6, new Label("Anonymous rows"), state, revoke);
        box.setMinWidth(0);
        return box;
    }

    /**
     * The remembered sign-ins: how many are held, and the one control that deletes them.
     *
     * <h3>Why this exists at all</h3>
     *
     * <p>A slot whose token expired keeps its name, username, arm and server so the picker can offer it
     * again. None of that authorises anything — a username opens nothing — but it is <b>personal data at
     * rest, and it outlives the credential it came with</b>. Data kept on somebody's behalf needs a way to
     * remove it that does not require knowing which file it is in, and {@code signout} only reaches a slot
     * you can still name. This is that way, and it is the reason the feature was acceptable rather than
     * merely convenient.
     *
     * <p>Live slots are untouched. Forgetting an identity you are currently asking as would end a session
     * from a control that says it is only deleting a name, which is the kind of surprise that teaches
     * people not to press anything in a settings panel.
     *
     * <p>No confirmation dialog, deliberately: this deletes in the safe direction — the worst it costs is
     * typing a username again — and a dialog in front of the one control that removes personal data makes
     * removing it feel like the risky option, which is backwards.
     */
    private javafx.scene.Node buildRememberedSetting() {
        Label state = new Label();
        state.setWrapText(true);
        state.setMinHeight(Region.USE_PREF_SIZE);
        Button forget = new Button("Forget them");
        forget.setOnAction(event -> forgetRemembered());
        rememberedState = state;
        rememberedForget = forget;
        showRemembered();
        VBox box = new VBox(6, new Label("Remembered sign-ins"), state, forget);
        box.setMinWidth(0);
        return box;
    }

    /** Kept so {@link #showRemembered} can disable it when there is nothing left to forget. */
    private Button rememberedForget;

    /** Re-reads the cache and says what is remembered. Called wherever the slot list is re-read. */
    private void showRemembered() {
        if (rememberedState == null)
            return;
        int count;
        try {
            count = (int) new SessionCache(Path.of("conf")).allSlots(System.currentTimeMillis())
                .stream().filter(slot -> !slot.live()).count();
        } catch (Exception e) {
            rememberedState.setText("The session cache could not be read, so this cannot say what is"
                                    + " remembered: " + e.getMessage());
            rememberedForget.setDisable(true);
            return;
        }
        rememberedState.setText(rememberedDescription(count));
        rememberedForget.setDisable(count == 0);
    }

    /**
     * What the Settings view says about remembered sign-ins.
     *
     * <p>Static and separate from the control, as {@link #anonymousRowsDescription} is, so the words can
     * be checked without a toolkit — and these are words about personal data, which makes being wrong
     * about what is kept worse than being wrong about a colour.
     */
    static String rememberedDescription(int count) {
        if (count == 0)
            return "Nothing is remembered. When a session expires, this window keeps the slot's name,"
                   + " username, arm and server — never the token — so you can sign back in with one"
                   + " click. Forgotten after "
                   + SessionCache.REMEMBERED_MILLIS / 86400000 + " days, or when you sign the slot out.";
        return count + " expired sign-in" + (count == 1 ? " is" : "s are") + " remembered: the slot name,"
               + " username, arm and server, and no token. They are offered in the picker in grey, are"
               + " forgotten after " + SessionCache.REMEMBERED_MILLIS / 86400000
               + " days, and can be forgotten now. Live sessions are not touched.";
    }

    /** Deletes every remembered identity, leaving the live sessions alone. */
    private void forgetRemembered() {
        int forgotten = 0;
        try {
            SessionCache cache = new SessionCache(Path.of("conf"));
            for (SessionCache.Slot slot : cache.allSlots(System.currentTimeMillis()))
                if (!slot.live()) {
                    cache.clear(slot.name());
                    forgotten++;
                }
        } catch (Exception e) {
            status.setText("✖ The remembered sign-ins could not be forgotten: " + e.getMessage());
            showRemembered();
            return;
        }
        status.setText(forgotten == 0 ? "There was nothing remembered to forget."
                       : "Forgot " + forgotten + " remembered sign-in" + (forgotten == 1 ? "" : "s")
                         + "; the live sessions are untouched.");
        // The picker is showing those grey rows, so it has to be re-read rather than left holding names
        // that are no longer in the file -- and refreshSlots says what is remembered afterwards.
        refreshSlots();
    }

    /**
     * Wraps the settings in something that can be scrolled when the window is short.
     *
     * <h3>What AS_NEEDED does and does not buy</h3>
     *
     * <p>It buys the half that matters: no bar at all until the content overflows, so a tall window
     * looks exactly as it did. It does NOT buy an overlay. {@code ScrollPaneSkin.layoutChildren} sets
     * {@code contentWidth = w - vsbWidth} when the bar is visible, so the bar takes its width out of
     * the content and the panel re-wraps as it appears — and {@code ScrollBarPolicy} offers only
     * NEVER, ALWAYS and AS_NEEDED, with nothing floating among them in OpenJFX 25. CSS cannot recover
     * it either, because the space is reserved by the skin's layout before any style is applied; a
     * genuinely overlaid bar needs a {@code ScrollPaneSkin} of one's own, which is a large thing to
     * own for a settings panel.
     *
     * <p>{@code fitToWidth} is what makes the wrapping work at all: without it the content keeps its
     * preferred width, the labels never re-wrap, and a horizontal bar appears instead of the text
     * fitting. The horizontal one is then refused outright — settings should wrap, never scroll
     * sideways.
     *
     * <p>No background of its own. Modena paints both the pane and its viewport in {@code -fx-background},
     * which is the same colour the panel behind it already has in either theme — so left alone it is
     * invisible, and a transparent override would be a rule to maintain for no change on screen.
     */
    private static javafx.scene.Node scrollable(javafx.scene.Node content) {
        // THE PROSE OF A TAB, MARKED AS SUCH. Everything wrapped here is an explanation or a summary
        // meant to be read, and Modena derives its ink from the background through a ladder that lands
        // on a mid grey -- fine on a diagram, thin for a paragraph, thinner for a monospaced table of
        // counts. The class is put on the CONTENT and styles that node alone: -fx-text-fill does not
        // inherit in JavaFX, so a container passed here is unaffected and so is everything inside it,
        // which is what keeps a table's cells out of it.
        content.getStyleClass().add("readable-prose");
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.AS_NEEDED);
        return scroll;
    }

    /**
     * The read-scope panel: the scenarios, and the catalogue they are built from.
     *
     * <h3>Why a panel and not tabs in the editor</h3>
     *
     * <p>The catalogue is read, not edited. A tab you can type into but cannot save back is a trap — the
     * name would go on claiming to be the catalogue's probe while holding something else — so these are
     * shown here and copied INTO the pad when somebody wants to change one. The pad stays the one thing
     * that is yours and is saved.
     *
     * <h3>A scenario answers in one tab, not one per probe</h3>
     *
     * <p>Thirty steps would be thirty tabs, and the comparison is between the ROWS: probe, caller,
     * count, verdict. That is a table, which this window already knows how to show, copy and pin.
     */
    private javafx.scene.Node buildProbesPanel() {
        ListView<Scenario> scenarioList = new ListView<>();
        scenarioList.getItems().setAll(Scenarios.all());
        scenarioList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Scenario scenario, boolean empty) {
                super.updateItem(scenario, empty);
                setText(empty || scenario == null ? null
                        : scenario.name() + "  (" + scenario.kind().label() + ")");
            }
        });
        scenarioList.setPrefHeight(130);
        scenarioList.setMinHeight(90);

        Label scenarioNote = new Label("Pick a scenario.");
        scenarioNote.setWrapText(true);
        scenarioNote.setMinHeight(Region.USE_PREF_SIZE);
        scenarioNotes = scenarioNote;

        VBox parameterFields = new VBox(4);
        java.util.Map<String, TextField> parameterBoxes = new java.util.LinkedHashMap<>();
        Button runScenario = new Button("Run scenario");
        runScenario.setGraphic(Icons.play(14));
        runScenario.setGraphicTextGap(6);
        runScenario.setDisable(true);
        // The way back out of a filtered probe list. A ListView has no discoverable deselect, and once
        // a scenario narrows the probes below, a narrow slice would otherwise leave no obvious route
        // back to the whole catalogue.
        Button clearScenario = new Button("Clear");
        clearScenario.setDisable(true);
        clearScenario.setOnAction(e -> scenarioList.getSelectionModel().clearSelection());


        ListView<Probe> probeList = new ListView<>();
        probeList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Probe probe, boolean empty) {
                super.updateItem(probe, empty);
                setText(empty || probe == null ? null
                        : probe.name() + "  (" + probe.coverage().label() + ")");
            }
        });
        probeList.setPrefHeight(150);
        probeList.setMinHeight(90);

        Label probeNote = new Label();
        probeNote.setWrapText(true);
        probeNote.setMinHeight(Region.USE_PREF_SIZE);
        probeNotes = probeNote;

        probePreview.setEditable(false);
        // No caret line and no line numbers: both say "you are typing here", and the whole point of this
        // box is that you are not. It stays selectable, which is how a statement gets copied somewhere
        // this window does not reach.
        probePreview.setHighlightCurrentParagraph(false);
        probePreview.setFocusTraversable(false);
        // The control's own fit mode, rather than a height computed here. RichTextArea documents that
        // wrapText hides the horizontal scroll bar and useContentHeight disables the vertical one and
        // makes the preferred height the content's -- which is the whole problem in a panel this narrow,
        // where two scroll bars over a one-line statement left a sliver of text between them. Letting
        // the control measure itself also means the font-size spinner needs nothing here: the box grows
        // with the text because that IS its preferred height. The panel around it already scrolls, so a
        // preview of every probe simply makes that scroll longer.
        probePreview.setWrapText(true);
        probePreview.setUseContentHeight(true);

        // Named for what it does rather than for one statement, because what it pastes is whatever the
        // preview is showing: one probe when one is picked, otherwise every probe in the list.
        Button intoEditor = new Button("Paste into the editor");

        // The ONE place that decides what the preview holds and what the button will therefore paste --
        // the same discipline as syncScenarioTrigger, and for the same reason: two listeners setting one
        // control is how the pair comes to disagree.
        Runnable syncPreview = () -> {
            Probe picked = probeList.getSelectionModel().getSelectedItem();
            List<Probe> shown = picked != null ? List.of(picked) : List.copyOf(probeList.getItems());
            probePreview.setText(asPastedBlocks(shown));
            boolean anything = !shown.isEmpty();
            // Hidden rather than emptied when there is nothing to show: an empty code box reads as a
            // control that failed, which is why the result strip is taken away rather than shown blank.
            probePreview.setVisible(anything);
            probePreview.setManaged(anything);
            intoEditor.setDisable(!anything);
            probeNote.setText(picked != null
                ? picked.coverage().meaning() + "\n\n" + picked.summary()
                : shown.size() + " probe" + (shown.size() == 1 ? "" : "s") + " previewed below."
                  + " Pick one to read what it asks and preview it alone.");
        };
        probeList.getSelectionModel().selectedItemProperty().addListener(
            (o, was, probe) -> syncPreview.run());

        // What the list shows, and therefore what the preview previews. The probe selection is dropped
        // first: a probe held over from the previous scenario would be a selection the new list does
        // not contain.
        java.util.function.Consumer<List<Probe>> showProbes = probes -> {
            probeList.getSelectionModel().clearSelection();
            probeList.getItems().setAll(probes);
            syncPreview.run();
        };

        intoEditor.setOnAction(e -> {
            String pasted = probePreview.getText();
            if (pasted.isBlank())
                return;
            // Appended as a block of its own, never replacing the pad: the pad is the operator's and a
            // control that overwrote it would lose whatever was being written.
            statementBox.insertAtCaret((statementBox.getText().isBlank() ? "" : "\n\n") + pasted);
            Probe picked = probeList.getSelectionModel().getSelectedItem();
            status.setText(picked != null
                ? "'" + picked.name() + "' added to the editor."
                : probeList.getItems().size() + " statements added to the editor.");
        });

        scenarioList.getSelectionModel().selectedItemProperty().addListener((o, was, scenario) -> {
            parameterFields.getChildren().clear();
            parameterBoxes.clear();
            clearScenario.setDisable(scenario == null);
            if (scenario == null) {
                scenarioNote.setText("Pick a scenario.");
                scenarioBlocked = "no scenario is selected";
                // Back to the whole catalogue. A probe list left showing the scenario you just dropped
                // would be a filter with nothing on screen naming it.
                showProbes.accept(Probes.all());
                syncScenarioTrigger();
                return;
            }
            // What it needs, BEFORE it is run. A scenario that fails its preconditions on probe seven
            // has already measured six, and a verdict drawn from fewer callers than it names reads
            // exactly like a pass.
            String missing = ScenarioRunner.missingPreconditions(
                scenario, Path.of("conf"), windowServer(), System.currentTimeMillis());
            scenarioNote.setText(scenario.summary()
                + "\n\n" + scenario.probes().size() + " probe"
                + (scenario.probes().size() == 1 ? "" : "s")
                + (scenario.callerSlots().isEmpty() ? ", asked with no session"
                   : ", asked as " + String.join(", ", scenario.callerSlots()))
                + (missing == null ? "\n\nReady." : "\n\n✖ " + missing)
                // Said BEFORE it is run, not discovered afterwards: an analysing scenario takes three
                // round trips per step with a minute's arm on each, and this panel has no column for
                // the SQL and the plan those trips exist to collect. Running one here is minutes spent
                // for counts that a plain run would have given in seconds.
                + (scenario.analyses()
                   ? "\n\nNote: this scenario collects the SQL and the query plan behind each read, and"
                     + " this panel can only show counts. Run it from the terminal — kbs scenario "
                     + scenario.name() + " — to see them."
                   : ""));
            // runSuppliedParameters(), not parameters(): a placeholder the CATALOGUE binds is not the
            // operator's to fill, and a field for it would invite the one value this tool must never be
            // handed -- a real capability token. Supplying one is refused anyway (ScenarioPlan skips the
            // step and says why), so the field would be a box whose every use is an error.
            for (Probe probe : scenario.probes())
                for (String parameter : probe.runSuppliedParameters())
                    parameterBoxes.computeIfAbsent(parameter, name -> {
                        TextField field = new TextField();
                        field.setPromptText(name);
                        parameterFields.getChildren().add(labelled(name, field));
                        return field;
                    });
            // The probes this scenario asks about, and only those. For the four coverage slices this
            // repeats the label already on every row; for 'no-session' (the anonymous probes) and
            // 'scope-sql' (a hand-picked three) it is the only place that membership is visible.
            showProbes.accept(scenario.probes());
            scenarioBlocked = missing;
            syncScenarioTrigger();
        });
        scenarioTrigger = runScenario;
        runScenario.setOnAction(e -> runScenario(scenarioList.getSelectionModel().getSelectedItem(),
                                                 parameterBoxes, runScenario));

        showProbes.accept(Probes.all());

        VBox box = new VBox(10,
            new Label("Scenarios"), scenarioList, scenarioNote, parameterFields,
            new HBox(6, runScenario, clearScenario),
            new javafx.scene.control.Separator(),
            // The button sits UNDER the preview, in reading order: you read what is there, then paste
            // it. A button above the thing it pastes reads as a control for something else. The cost is
            // the fold -- the preview grows with its content, and the whole catalogue runs well past
            // the height of this panel, so on arrival the button is reached by scrolling. Capping
            // the preview to keep it in view would put a scroll bar back inside the preview, which is
            // the thing useContentHeight was adopted to remove.
            new Label("Probes"), probeList, probeNote, probePreview, intoEditor);
        box.setPadding(new Insets(10));
        box.setMinWidth(0);
        return box;
    }

    /**
     * The probes as they go into the pad: a comment naming the probe and its coverage, then its
     * statement.
     *
     * <p>One function for the preview and for the paste, because the button's whole promise is that what
     * is on screen is what lands in the editor.
     *
     * <p>The statement is the COUNT ({@code select count(1) as n ...}), never {@code rowsDql}. The rows
     * variant of a personal-data probe selects names and emails -- {@code booker-details-without-session}
     * reads {@code person_firstName, person_lastName, person_email} -- and a control that pasted the
     * whole catalogue's worth in one click would put them in the pad and, once run, in the run log.
     *
     * <p>Parameters are left as they are written ({@code $1}). The panel's parameter fields belong to the
     * scenario runner; a statement that arrived with values already substituted would no longer be the
     * catalogue's probe, which is the one thing this panel exists to show faithfully.
     *
     * <p>The caller is in the comment because the statement alone does not identify the probe. The
     * {@code enforced} slice previews {@code persons-visible} and {@code persons-without-session} as the
     * same {@code select count(1) as n from Person}, and {@code in-progress} does the same for
     * {@code my-bookings} and {@code bookings-in-my-centres} over {@code Document}. Worse than ambiguity:
     * the pad runs every statement as whichever caller the picker holds, so a pasted pair comes back with
     * two equal counts that look like agreement. The comment is the only thing saying they were never
     * meant to be asked by the same caller.
     */
    private static String asPastedBlocks(List<Probe> probes) {
        StringBuilder blocks = new StringBuilder();
        for (Probe probe : probes) {
            if (blocks.length() > 0)
                blocks.append("\n\n");
            blocks.append("// ").append(probe.name())
                  .append(" \u2014 ").append(probe.coverage().label())
                  .append(" \u2014 ").append(probe.callerLabel())
                  .append('\n').append(probe.dql());
        }
        return blocks.toString();
    }

    /** The scenario Run button, and the two facts that decide whether it is live. */
    private Button scenarioTrigger;
    private boolean scenarioRunning;
    private String scenarioBlocked = "no scenario is selected";

    /**
     * The ONE place that enables or disables the scenario Run button.
     *
     * <p>Two facts decide it and they changed in two different listeners, which is how it came to be
     * re-enabled while a run was still in flight: picking a different scenario mid-run computed that
     * scenario's preconditions and enabled the button over the top of a running one.
     */
    /**
     * Takes or releases the one-run-at-a-time mutex, and tells every control that reads it.
     *
     * <p>A method rather than an assignment because the flag has readers in two panels now, and the
     * bug this replaces was exactly a site that set the field and told one of them: the guard in
     * {@link #syncSweep} was written, was correct, and was never evaluated at the moment a scenario
     * started — so "Run sweep" stayed live for the whole run. Assigning the field directly is what
     * made that possible, so there is nowhere left to do it.
     */
    private void takeRunMutex(boolean running) {
        scenarioRunning = running;
        syncScenarioTrigger();
        syncSweep();
        // A WRITE RUN COUNTS TOO, and it is the one that signs in as somebody else on purpose. Left
        // out, the Run button in the write panel would stay live under a sweep -- two threads calling
        // CallerSession.restore on one connection, which is the identity leak this mutex exists to
        // prevent, and a write answered as the other run's caller is worse than a count.
        syncWritePanel();
        // And the write SWEEP, which is the heaviest writer of the three.
        syncWriteSweepPanel();
    }

    private void syncScenarioTrigger() {
        if (scenarioTrigger != null)
            scenarioTrigger.setDisable(scenarioRunning || scenarioBlocked != null);
    }

    /** Kept so a theme flip can repaint them, as it does every other quiet label. */
    private Label scenarioNotes, probeNotes;

    /**
     * Runs a scenario off the FX thread and shows the whole run as ONE table.
     *
     * <p>A row per step — probe, caller, what came back, how long, and the verdicts — because the
     * comparison this exists for is between the rows. Thirty tabs would be thirty places to look for a
     * difference that is three columns wide.
     */
    private void runScenario(Scenario scenario, java.util.Map<String, TextField> parameterBoxes, Button trigger) {
        if (scenario == null)
            return;
        java.util.Map<String, Object> values = new java.util.LinkedHashMap<>();
        parameterBoxes.forEach((name, field) -> {
            String typed = field.getText();
            if (typed != null && !typed.isBlank())
                values.put(name, QueryParameters.asValue(typed.trim()));
        });
        trigger.setDisable(true);
        // The SAME mutex Run and Analyze take, not a button of its own. ClientRuntime wraps the process's
        // single bus, so a statement started during a scenario is not a second connection: its
        // try-with-resources closes the bus the scenario is still using, and both threads call
        // CallerSession.restore on one session -- so a probe can be answered as the statement's caller
        // while the table reports the scenario's. That is the identity leak this window is arranged
        // against, and every other long path here takes this mutex.
        setBusy(true);
        takeRunMutex(true);
        syncRerun();
        ResultView view = targetView(false);
        // WHICH HOST, on the strip, for the reason the terminal prints it before any count: this tool is
        // pointed at production deliberately and legitimately, and what it must not do is look the same
        // while doing it. The per-step callers are the table's own column -- a scenario has three -- but
        // the host is one fact for the whole run, so the strip is where it belongs.
        // THE HOST THE RUN ASKS. serverFor lets a slot's own server win over the box, because a
        // session is minted for one host -- so a box naming one server over slots signed in on another
        // put "asked on <box>" above a run asked somewhere else. For a tool whose whole output is
        // "which caller could read what, on which host", a heading that is not the host is the shape of
        // every confusion this file's comments catalogue. Same call the sweep panel uses.
        ServerEndpoint host = ScenarioRunner.serverFor(scenario, Path.of("conf"), windowServer(),
                                                       System.currentTimeMillis());
        view.statement = scenario.name() + " — " + scenario.summary()
                         + "\n\nasked on " + (host == null ? "(no server selected)" : host.describe());
        view.statementIsExecutable = false;
        // Cleared rather than left: targetView reuses the tab in front when it is not pinned, so a
        // scenario run into a tab that last held a statement would otherwise keep THAT statement's
        // caller on the strip — one name above a run that asked as three. The per-step callers are the
        // table's own column, which is where a scenario's answer to "who asked" belongs.
        view.origin = ResultOrigin.NONE;
        view.originLive = false;
        view.showStatement(showStatement.isSelected());
        running(view, scenario.name(), "running…", "Running the '" + scenario.name() + "' scenario…");
        List<String[]> rows = new java.util.ArrayList<>();
        Tally tally = new Tally();
        // Resolved on the FX thread above: the server box is a control and the worker must not touch it.
        // It is also what lets a session-less scenario run at all -- no slot can say which host then.
        ServerEndpoint windowEndpoint = host;
        Thread worker = new Thread(() -> {
            String failure = null;
            try {
                ScenarioRunner.run(scenario, Path.of("conf"), windowEndpoint, KbsDataSource.ID,
                    timeoutMillis, values,
                    endpoint -> KbsCliUiVariablesResolver.connect(endpoint, timeoutMillis),
                    outcome -> {
                        // An arm mismatch is the catalogue's own shape -- a front-office probe will be
                        // skipped for every back-office caller, in every run, for ever -- so it is
                        // counted rather than listed. Every other skip stays a row: "no value was given
                        // for <eventId>" is a probe somebody MEANT to ask, and a table that swallowed
                        // it would let a scenario report on half of itself.
                        if (outcome.step().structural())
                            tally.addNotApplicable();
                        else {
                            rows.add(rowOf(outcome));
                            tally.add(outcome);
                        }
                    });
            } catch (Exception e) {
                failure = String.valueOf(e.getMessage());
            }
            String refusal = failure;
            Platform.runLater(() -> {
                results.getSelectionModel().select(view.tab);
                view.showRows();
                if (refusal != null && rows.isEmpty()) {
                    view.clearRows();
                    copy.setDisable(true);
                    settled(view, scenario.name(), "refused");
                    describe(view, "✖ " + refusal);
                } else if (refusal != null) {
                    // A run that BROKE PART WAY is not a short run. The rows collected before it stopped
                    // are real, so they are shown -- but the tally below them would have read
                    // "✓ 5 steps · 4 held" in green over a scenario that never reached step 6, with the
                    // error printed nowhere. A scenario reporting on part of itself as though it were
                    // the whole is the failure this panel hides arm mismatches carefully to avoid.
                    Result partial = new Result(SCENARIO_COLUMNS, rows,
                        rows.size() + " step" + (rows.size() == 1 ? "" : "s") + ", then it stopped",
                        SCENARIO_COLUMNS.length - 1);
                    show(view, partial);
                    settled(view, scenario.name(), "stopped at " + rows.size());
                    describe(view, PROBLEM_MARK + " The run stopped after " + rows.size() + " step"
                             + (rows.size() == 1 ? "" : "s") + " of " + scenario.probes().size()
                             + " probe" + (scenario.probes().size() == 1 ? "" : "s") + ": " + refusal
                             + " — what is below is part of a run, not a result.");
                } else {
                    Result result = new Result(SCENARIO_COLUMNS, rows,
                        rows.size() + " step" + (rows.size() == 1 ? "" : "s")
                        + tally.notApplicableSuffix(),
                        SCENARIO_COLUMNS.length - 1);
                    show(view, result);
                    settled(view, scenario.name(), tally.title());
                    describe(view, tally.line(scenario.name(), rows.size()));
                }
                setBusy(false);
                syncRerun();
                // Re-asked rather than assumed: the scenario selected NOW may not be the one that ran,
                // and may hold no live session. Enabling it unconditionally offered a run that could only
                // end in "refused", over a panel already saying "sign in first" -- which is why the
                // release goes through takeRunMutex, where syncScenarioTrigger re-asks.
                takeRunMutex(false);
            });
        }, "kbs-ui-scenario");
        // Daemon, like the query worker beside it. A window closed mid-scenario otherwise leaves the JVM
        // alive while the thread goes on arming, reading and collecting plans against a real server for
        // minutes, with nothing left on screen to show for any of it.
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * How many lines {@code text} takes when wrapped to {@code width}, in {@code font}.
     *
     * <p>Laid out by the toolkit's own text engine rather than guessed from a character count, so it is
     * right for whatever font and size the theme is using. Returns 1 for a width nothing has laid out
     * yet — the listener on the strip's width asks again the moment there is one.
     */
    private static int wrappedLines(String text, double width, javafx.scene.text.Font font) {
        if (text == null || text.isEmpty() || width <= 0)
            return 1;
        javafx.scene.text.Text oneLine = new javafx.scene.text.Text("X");
        oneLine.setFont(font);
        double lineHeight = oneLine.getLayoutBounds().getHeight();
        if (lineHeight <= 0)
            return 1;
        javafx.scene.text.Text whole = new javafx.scene.text.Text(text);
        whole.setFont(font);
        whole.setWrappingWidth(width);
        return (int) Math.ceil(whole.getLayoutBounds().getHeight() / lineHeight);
    }

    // ───────────────────────────────── The sweep panel ─────────────────────────────────

    /** Whether to ask as a caller with no session — the half that needs only a host. */
    private final CheckBox sweepAnonymous = new CheckBox("a caller with no session");

    /** Whether to ask as every slot holding a live session. */
    private final CheckBox sweepSignedIn = new CheckBox("each signed-in caller");

    private final Button sweepRun = new Button("Run classes sweep");
    private final Button sweepBoth = new Button("Run both");
    private final Button sweepRecord = new Button("Record this run");
    private Label sweepNote, sweepProgress, sweepAgainst;

    /**
     * How far through the run is, as a bar above the line that counts it.
     *
     * <p>DETERMINATE, and that is the point rather than a detail: the panel already says how many counts
     * a run will be before anybody presses anything, so there is a denominator and an indeterminate
     * barber's pole would be throwing it away. A sweep is 548 counts against staging and some of them are
     * over millions of rows — what an operator wants to know at step 300 is whether to wait, and only a
     * fraction answers that.
     *
     * <p>It is not a second opinion about the count. The fraction and the sentence under it are set in the
     * same block from the same {@code done}, so a bar that disagreed with the words would have to be made
     * to disagree.
     */
    private javafx.scene.control.ProgressBar sweepBar;
    private final ListView<SweepCensus.Difference> sweepDiff = new ListView<>();
    /** What that list says when it is empty and a classes sweep is what fills it. */
    static final String SWEEP_DIFF_PLACEHOLDER = "Run a sweep to compare it with the last recording.";

    /**
     * One line of the declaration block: a heading, a finding under it, or a closing count.
     *
     * <p>A record rather than a styled string, because the diff list above it paints findings by asking
     * {@code change().worthReporting()} and this one would otherwise have to sniff its own text to
     * decide what is a heading. A list that reads its own output back to style it restyles itself
     * differently the day somebody rewords a sentence.
     */
    private record DeclaredLine(String text, boolean heading, boolean finding) {}

    /**
     * One recorded answer as the declaration block reads it: what came back, under WHICH census key.
     *
     * <p>The key is carried rather than rebuilt because the status bar has to intersect the
     * declaration's findings with the diff's movements, and those two speak in census keys. Rebuilding
     * one from an entity and a slot would be a second spelling of {@code SweepCensus.keyFor}, which is
     * the shape of mistake that makes two panels disagree about the same root.
     */
    private record SweptAnswer(String key, boolean answered) {}

    /**
     * What the diff found, for the status bar — returned rather than recomputed.
     *
     * <h3>Why the panels hand this back instead of the bar working it out again</h3>
     *
     * <p>Because a second pass over {@code sweptAnswers} asking {@code VisibilityDeclaration} the same
     * questions would be a second opinion to keep in step, which is the trap this window's javadocs
     * keep naming. Each panel already reaches these conclusions to draw itself; the bar only chooses a
     * colour and a sentence from them.
     *
     * @param opened   census keys that moved THE WRONG WAY — opened or widened. Not every reported
     *                 change: a root that CLOSED is also worth reporting and is not a reason to go red
     * @param moved    how many pairs changed at all in a way the diff reports, worsening or not
     * @param compared whether there was a census to compare with at all. A first run has nothing
     *                 moved because nothing COULD have moved, which is a different statement and must
     *                 not be read as a clean comparison
     */
    record DiffTally(java.util.Set<String> opened, int moved, boolean compared) {

        static DiffTally none() {
            return new DiffTally(java.util.Set.of(), 0, false);
        }
    }

    /**
     * What this run is against the declaration, for the status bar. See {@link DiffTally} for why it is
     * returned and not recomputed.
     *
     * @param findingKeys census keys that are a finding in either direction — served to a caller
     *                    outside the audience, or refused one inside it. Keys, so the bar can
     *                    intersect them with {@link DiffTally#opened}: a root that opened and is
     *                    declared public is a page starting to WORK, and must not be painted as a fault
     * @param findings    how many there are, standing ones included. This number does not get smaller
     *                    by being ignored, which is why it is said in words and never in the colour
     * @param undeclared  classes in the model with no row at all — the one thing {@code kbs sweep}
     *                    calls a refusal rather than a finding, and the bar agrees with it
     * @param incomplete  why this run cannot be called clean even if it found nothing: a half nobody
     *                    swept, a slot with no confirmed arm, a table the database does not have.
     *                    Empty when the run was complete, which is the ONLY way to a green bar
     */
    record DeclarationTally(java.util.Set<String> findingKeys, int findings, int undeclared,
                            List<String> incomplete) {

        static DeclarationTally none() {
            return new DeclarationTally(java.util.Set.of(), 0, 0,
                                        List.of("this run recorded no answer"));
        }
    }

    /**
     * What this run says against the DECLARATION, which is a different question from the diff above it.
     *
     * <p>The diff answers "what moved since last time", so a root wrongly open in November and wrongly
     * open in December reads as UNCHANGED and this panel went quiet on exactly the standing faults.
     * This answers "what is wrong". Both belong on screen, because neither is the other.
     */
    private final ListView<DeclaredLine> sweepDeclared = new ListView<>();

    private Label sweepDeclaredNote;

    /** This run's answers, kept between the run and the record that may follow it. */
    private final java.util.Map<String, SweepCensus.Answer> sweptAnswers = new java.util.LinkedHashMap<>();

    /** The model's entity list AS THIS RUN SAW IT, so a record can forget the roots that have left. */
    private java.util.Set<String> sweptEntities = java.util.Set.of();

    /** How many steps broke in the tool — the number that decides whether a FIRST census may be written. */
    private int sweptBroke;
    /**
     * How many steps the run SET OUT to ask, so a first census can refuse a run with holes in it.
     *
     * <p>Counting what broke is not enough, which is how the first version of the guard missed its own
     * case: a step that is SKIPPED, and one that answers with no count, both record nothing and
     * increment nothing. A first census written with those holes reports the missing roots as
     * {@code NEW} on every later run — deliberately not a finding — so a root that was wide open reads
     * as a clean run for as long as nobody re-records. Comparing what was answered against what was
     * planned catches every way of not answering, including a run that stopped half way.
     */
    private int sweptPlanned;

    /** The host this run asked, which is the census it may be recorded into and no other. */
    private String sweptHost;

    /**
     * The arm each slot of THIS run was confirmed as — read from the same cache the run reads, which
     * {@code ScenarioRunner.confirmedArms} explains makes it as good as the token for a run that
     * completed. Empty when nothing was signed in, and then only the tier that needs no arm is judged.
     */
    private java.util.Map<String, VisibilityDeclaration.Arm> sweptArms = java.util.Map.of();

    /** The same, as the codes the census file records. */
    private java.util.Map<String, String> sweptArmCodes = java.util.Map.of();

    /**
     * This run's arm for one caller, where a caller with NO SESSION is a null name and has none.
     *
     * <p>A guard rather than a bare {@code get}: {@code Map.of()} and {@code Map.copyOf} reject a null
     * KEY on lookup, at every size, so the obvious call threw {@code NullPointerException} on the first
     * anonymous step of every sweep — which is step one of the default run.
     */
    private VisibilityDeclaration.Arm armOf(String caller) {
        return caller == null ? null : sweptArms.get(caller);
    }

    private boolean sweepRunning;
    /** Set while a "Run both" waits for the classes leg to finish, so it can start the fields leg. */
    private boolean bothQueued;

    /**
     * Every root in the model, asked and compared — the panel the diff lives in.
     *
     * <h3>Why this is a fourth view and not a third tab of the probes panel</h3>
     *
     * <p>Three reasons, and none of them is room. The probes panel's content model is "pick a scenario,
     * see its probes, read a verdict per probe from its invariants" — and a sweep has <b>no</b>
     * invariants, deliberately: {@code Event} and {@code Organization} are SUPPOSED to answer a visitor,
     * so asserting across the model would assert working pages shut. Its verdict is the diff against the
     * last recording, and there is nowhere in a per-probe verdict column for a diff to go.
     *
     * <p>Second, that panel's scenario list is uniformly {@link Scenarios#all()}, and the sweep must not
     * be in it: {@link Scenarios} is built at class-initialisation, before the model has loaded, so a
     * registered sweep would be built from an empty model and report a clean run over nothing. The guard
     * against that is {@code EntitySweepCheck}, which pins that no registered scenario holds a generated
     * probe — putting the sweep in the list to get it on screen would park a special case directly beside
     * the check that exists to prevent it. {@link EntitySweep#scenario} is called HERE, at the moment of
     * the run, with the model this process actually loaded.
     *
     * <p>Third, the probes panel is already the fullest in the window; its preview alone grows past the
     * panel's width. Adding the controls, the progress, the diff and the record action to it would be
     * four more things in the view that had run out of room first.
     */
    /**
     * The write panel: what this caller may write, measured by actually writing.
     *
     * <p>It runs the REAL SHAPES — the writes a member legitimately makes, each declaring in advance
     * whether the rule should allow it, so the run has a verdict and not merely a tally. The census
     * that walks every class and verb is not here yet; {@code kbs write-sweep} still runs that.
     *
     * <p>Nothing here is reversible by an undo button, so the panel does not pretend otherwise: every
     * statement is sent for real, and what makes that safe is the companion that cannot succeed, not
     * the window. {@link WriteRunConfirmation} is the gate, and it is asked before a single statement
     * goes out.
     */
    private javafx.scene.Node buildWritePanel() {
        Label title = new Label("What this caller may write — and what it must not");
        title.setWrapText(true);
        title.setStyle("-fx-font-weight: bold;");

        writeNote = new Label("Each shape is a write a member legitimately makes, sent together with"
            + " a companion that CANNOT succeed: the statement executes, the rule judges it, and the"
            + " transaction is then rolled back, so nothing is left behind. Because each shape says in"
            + " advance what the rule should answer, a mismatch is a finding — either a rule has"
            + " changed or the probe is wrong.\n\nThe ids below are the ones that must NOT belong to"
            + " this caller. They are typed, never guessed: the caller's own ids are read as the"
            + " caller, but an id that should be somebody else's cannot be discovered that way, and an"
            + " invented one would be a real person's row. Leave one empty and its half is left out"
            + " and reported as not run — not as a pass.");
        writeNote.setWrapText(true);
        writeNote.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        writeNote.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);

        writeCaller.setOnAction(event -> syncWritePanel());
        writeCaller.setMaxWidth(Double.MAX_VALUE);
        Label callerLabel = new Label("Run as");
        HBox callerRow = new HBox(8, callerLabel, writeCaller);
        callerRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        HBox.setHgrow(writeCaller, Priority.ALWAYS);

        writeOtherPerson.setPromptText("another person's id");
        writeOtherAttendance.setPromptText("another person's attendance id");
        writeOtherConversation.setPromptText("a conversation this caller is NOT in");
        for (TextField box : new TextField[]{writeOtherPerson, writeOtherAttendance,
                                             writeOtherConversation})
            box.textProperty().addListener((o, was, is) -> saveWriteIds(writeIdsLoadedFor));
        javafx.scene.layout.GridPane ids = new javafx.scene.layout.GridPane();
        ids.setHgap(8);
        ids.setVgap(6);
        ids.addRow(0, new Label("Other person"), writeOtherPerson);
        ids.addRow(1, new Label("Other attendance"), writeOtherAttendance);
        ids.addRow(2, new Label("Other conversation"), writeOtherConversation);

        writeRunShapes.setText(WriteRunConfirmation.runLabel("the real shapes"));
        writeRunShapes.setOnAction(event -> runWriteShapes());
        writeRunShapes.setDefaultButton(false);

        writeRefusal.setWrapText(true);
        writeRefusal.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        writeRefusal.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        writeProgress.setWrapText(true);
        writeProgress.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        // The list scrolls itself; the panel around it is short. A ListView inside a ScrollPane is
        // given unbounded height and then scrolls nothing, which the sweep panel's own note explains.
        writeResults.setPrefHeight(260);
        writeResults.setPlaceholder(new Label("Nothing to look at. The shapes themselves are in"
            + " the result tab; what lands here is a mismatch, a half nobody ran, or a write that"
            + " committed."));
        ((Label) writeResults.getPlaceholder()).setWrapText(true);

        refreshWriteCallers();
        VBox box = new VBox(10, title, writeNote, callerRow, ids, writeRunShapes, writeRefusal,
                            writeProgress, writeResults);
        box.setPadding(new javafx.geometry.Insets(12));
        return box;
    }

    /**
     * The entry the picker names, or every live one.
     *
     * <p>The read sweep asks every connected session in one run and tells them apart by a column; the
     * write side has the same column and the same reason to. What it does NOT share is the ids: see
     * {@link #writeMissingReason} for the half that has to be dropped per caller.
     */
    static final String EVERY_CALLER = "every signed-in caller";

    /** The sessions a run would be made as, in picker order. Empty when none is held. */
    private List<SessionCache.Entry> writeCallersToRun() {
        return writeCallersToRun(writeCaller.getValue());
    }

    /**
     * The same, for a slot named rather than read off the shapes' picker.
     *
     * <p>Two write panels now choose a caller — the shapes and the sweep — and a helper that reads one
     * picker directly would have answered the sweep's question about the shapes' caller. That is the
     * failure this window has already had once, in the picker that showed one caller and returned
     * another: what these name is who the writes are attributed to.
     */
    private List<SessionCache.Entry> writeCallersToRun(String chosen) {
        List<SessionCache.Entry> entries = new java.util.ArrayList<>();
        try {
            SessionCache cache = new SessionCache(Path.of("conf"));
            long now = System.currentTimeMillis();
            if (EVERY_CALLER.equals(chosen)) {
                for (SessionCache.Slot slot : cache.allSlots(now))
                    if (slot.live())
                        entries.add(slot.entry());
            } else if (chosen != null && !chosen.isBlank()) {
                SessionCache.Entry one = cache.load(now, chosen);
                if (one != null)
                    entries.add(one);
            }
        } catch (Exception unreadable) {
            // Reported by the refusal line rather than by an empty list that reads as "no sessions".
        }
        return entries;
    }

    /** The slots holding a live session, which are the only callers a write run can be made as. */
    private void refreshWriteCallers() {
        refreshWriteCallers(null);
    }

    /**
     * The same, after a sign-in, which is the one event that knows better than the picker does.
     *
     * <h3>Why a sign-in moves it and nothing else does</h3>
     *
     * <p>Signing in sets {@code selectedSlot} and says so in the status bar: "'bo' is now this window's
     * caller". Until 2026-12-12 this list did not hear it. Sign in a second user and the bar named one
     * caller while Run as went on naming the first -- and what Run as names is who the writes are
     * attributed to. The same disease as the button cell below, from the other end: two controls
     * disagreeing about whose session a run will use.
     *
     * <p>EVERY OTHER REFRESH STILL PRESERVES THE CHOICE. Opening a panel learns nothing about who the
     * caller should be, and neither does a sign-out; only a sign-in carries that. So the preference is
     * passed in rather than read from {@code selectedSlot}, which would let an unrelated refresh drag
     * the picker along behind a slot chosen elsewhere.
     *
     * <h3>Not to "every signed-in caller"</h3>
     *
     * <p>That entry exists in the list only BECAUSE a second slot appeared, so selecting it would mean
     * the event that created the option also chose it, landing the operator in a mode nobody picked.
     * And it multiplies what the next press sends -- the sweep is 367 steps and 734 statements per
     * caller. For a tool that writes, the broadest setting is the one that must always be deliberate.
     *
     * @param prefer the slot that has just signed in, or null to keep the current choice
     */
    private void refreshWriteCallers(String prefer) {
        String chosen = writeCaller.getValue();
        List<String> live = new java.util.ArrayList<>();
        try {
            for (SessionCache.Slot slot : new SessionCache(Path.of("conf"))
                    .allSlots(System.currentTimeMillis()))
                if (slot.live())
                    live.add(slot.name());
        } catch (Exception e) {
            // A cache that cannot be read is reported by the refusal line, not by an empty list that
            // looks like "no sessions".
            writeRefusal.setText("The remembered sign-ins could not be read: " + e.getMessage());
        }
        // Offered only when there IS more than one: a one-slot "every" reads as a second mode that
        // does the same thing.
        if (live.size() > 1)
            live.add(0, EVERY_CALLER);
        String target = prefer != null && live.contains(prefer) ? prefer
                      : chosen != null && live.contains(chosen) ? chosen
                      : live.isEmpty() ? null : live.get(0);
        // THROUGH THE SELECTION MODEL, and cleared first. Replacing the items under a ComboBox leaves
        // its button cell rendering a ROW while the value is still the old object -- so inserting
        // "every signed-in caller" at the top when a second slot signed in made the picker SHOW
        // "every signed-in caller" while getValue() went on answering "fo". The run then measured one
        // caller, truthfully, under a control that said it was measuring all of them. A picker that
        // can disagree with itself is worse here than in most windows: what it names is who the
        // writes are attributed to.
        writeCaller.getSelectionModel().clearSelection();
        writeCaller.setValue(null);
        writeCaller.getItems().setAll(live);
        if (target != null)
            writeCaller.getSelectionModel().select(target);
        // THE SWEEP'S PICKER IS FILLED FROM THE SAME SLOTS, through the same selection model and for
        // the same reason. One live-slot list, read once: two refreshes could show one panel a
        // caller the other had stopped offering.
        String sweepChosen = writeSweepCaller.getValue();
        String sweepTarget = prefer != null && live.contains(prefer) ? prefer
                           : sweepChosen != null && live.contains(sweepChosen) ? sweepChosen : target;
        writeSweepCaller.getSelectionModel().clearSelection();
        writeSweepCaller.setValue(null);
        writeSweepCaller.getItems().setAll(live);
        if (sweepTarget != null)
            writeSweepCaller.getSelectionModel().select(sweepTarget);
        syncWritePanel();
    }

    /** The slot's own entry, or null — a write run reaches the server THAT SLOT signed in to. */
    private SessionCache.Entry writeEntry() {
        String slot = writeCaller.getValue();
        if (slot == null)
            return null;
        try {
            return new SessionCache(Path.of("conf")).load(System.currentTimeMillis(), slot);
        } catch (Exception e) {
            return null;
        }
    }

    /** What the NEXT run would do — never what the last one did, which the rows beside it already say. */
    private String writeReadyLine(List<SessionCache.Entry> callers) {
        SessionCache.Entry first = callers.get(0);
        StringBuilder line = new StringBuilder("Next run: ");
        if (callers.size() == 1)
            line.append("as ").append(first.username())
                .append(" (").append(first.audience().optionValue()).append(")");
        else {
            line.append("as ").append(callers.size()).append(" callers — ");
            for (int i = 0; i < callers.size(); i++)
                line.append(i == 0 ? "" : ", ").append(callers.get(i).username())
                    .append(" (").append(callers.get(i).audience().optionValue()).append(")");
        }
        line.append(", on ").append(writeServer(first)).append(".");
        long outsiders = callers.stream().filter(each -> !VisibilityDeclaration.Arm.FRONT_OFFICE
            .code().equals(VisibilityDeclaration.Arm.codeForSession(each.audience().tokenCode(),
                                                                    each.username()))).count();
        if (outsiders > 0)
            line.append("  These shapes declare what a MEMBER may write, so for ")
                .append(outsiders == callers.size() ? "this caller" : "the others")
                .append(" they are readings, not verdicts.");
        return line.toString();
    }

    /**
     * Why a shape was not run for this caller — and the reason is not always "no id was given".
     *
     * <p>The id typed as ANOTHER person can be the next caller's OWN. Sent as them, the shape stops
     * being the one its name claims: "error, ANOTHER person" becomes a write against the caller's own
     * row, which the rule allows, and the run reports a member writing in somebody else's name. So the
     * half is dropped for that caller, and the row says which of the two reasons it was.
     */
    static String writeMissingReason(String shapeName, boolean person, boolean attendance,
                                     boolean conversation, String noOwnPerson,
                                     String noOwnAttendance, String noOwnConversation) {
        // Said before the collisions, because where ownership could not be established there is no
        // collision to report -- and "no id was given" would be a lie about a box that was filled in.
        //
        // The person comes from the session now, so its absence has a reason of its own, and the two
        // are not the same thing: a guest HAS no person, while a back-office caller's attendance
        // merely cannot be found by reading. Saying "could not be discovered" about a guest's person
        // would send a reader looking for something that does not exist.
        if (noOwnPerson != null && shapeName.contains("own person"))
            return noOwnPerson;
        if (noOwnAttendance != null && shapeName.contains("own attendance"))
            return noOwnAttendance;
        if (noOwnConversation != null && shapeName.contains("own conversation"))
            return noOwnConversation;
        if (person && shapeName.contains("ANOTHER person"))
            return "the id given is this caller's own person";
        if (attendance && shapeName.contains("ANOTHER attendance"))
            return "the attendance given is this caller's own";
        if (conversation && shapeName.contains("ANOTHER conversation"))
            return "the conversation given is one this caller is in";
        return "no id was given for it";
    }

    /** The first row of a statement scoped to one person, or null — a refusal and none are the same here. */
    private static Integer writeScopedId(String dql, Integer person, DqlRunner reader) {
        if (person == null)
            return null;
        try {
            DqlResult answer = reader.run(dql, new Object[]{person});
            if (answer.rowCount() > 0 && answer.value(0, 0) != null)
                return Integer.valueOf(String.valueOf(answer.value(0, 0)));
        } catch (RuntimeException e) {   // NumberFormatException is one of these
            return null;
        }
        return null;
    }

    /**
     * A line saying the first row this caller can read is not the row that is actually its own, or null.
     *
     * <p>Every OWN half used to be aimed by that first row, so a disagreement means the old tool was
     * writing at somebody else and calling it "own". The finding belongs to the READ scope: on this arm
     * the class is supposed to be row-scoped to the caller.
     */
    static String writeScopeDrift(String entity, Integer own, Integer firstReadable) {
        return own != null && firstReadable != null && !own.equals(firstReadable)
            ? PROBLEM_MARK + " this caller's own " + entity + " is " + own + ", but the first one it"
              + " can READ is " + firstReadable + " — on this arm " + entity + " is supposed to be"
              + " row-scoped to the caller, so that read is seeing somebody else's row."
            : null;
    }

    /**
     * The ids typed into the write panel, remembered PER SERVER.
     *
     * <p>Per server, and not merely per window, because the whole meaning of these three numbers is
     * "a row that is not this caller's". Carried to another host that is no longer true of them: id 6
     * on staging and id 6 somewhere else are two different people, and the shape would go on calling
     * itself "ANOTHER person" while writing wherever it landed. Remembered against the host they were
     * read on, they are either right or absent.
     *
     * <p>Row ids, and nothing else — no names, no tokens. The file sits beside the window's other
     * remembered state in {@code conf}.
     */
    private static java.nio.file.Path writeIdsFile() {
        return Path.of("conf", "write-shapes-ids.properties");
    }

    /** What was last typed for this host, or an empty table. */
    private static java.util.Properties writeIdsRemembered() {
        java.util.Properties properties = new java.util.Properties();
        try (java.io.InputStream in = java.nio.file.Files.newInputStream(writeIdsFile())) {
            properties.load(in);
        } catch (Exception none) {
            // No file yet, or an unreadable one: nothing remembered is the same answer as no file,
            // and a panel that refused to open over it would be worse than one that asks again.
        }
        return properties;
    }

    private void saveWriteIds(String server) {
        if (server == null || server.isBlank())
            return;
        java.util.Properties properties = writeIdsRemembered();
        putOrClear(properties, server + ".person", writeOtherPerson.getText());
        putOrClear(properties, server + ".attendance", writeOtherAttendance.getText());
        putOrClear(properties, server + ".conversation", writeOtherConversation.getText());
        try {
            java.nio.file.Files.createDirectories(writeIdsFile().getParent());
            try (java.io.OutputStream out = java.nio.file.Files.newOutputStream(writeIdsFile())) {
                properties.store(out, "Ids typed into the write panel, per server. Row ids only.");
            }
        } catch (Exception unwritable) {
            // Remembering is a convenience; failing to remember is not worth stopping a run for.
        }
    }

    /** An emptied box is forgotten rather than stored blank, so "nothing remembered" has one shape. */
    private static void putOrClear(java.util.Properties properties, String key, String value) {
        if (value == null || value.isBlank())
            properties.remove(key);
        else
            properties.setProperty(key, value.trim());
    }

    private void loadWriteIds(String server) {
        java.util.Properties properties = writeIdsRemembered();
        writeOtherPerson.setText(properties.getProperty(server + ".person", ""));
        writeOtherAttendance.setText(properties.getProperty(server + ".attendance", ""));
        writeOtherConversation.setText(properties.getProperty(server + ".conversation", ""));
    }

    /**
     * What to call an arm in a sentence — never the audience, which is the confusion itself.
     *
     * <p>A guest holds a FRONT-OFFICE token, so a bar reading "a front-office caller, so not a
     * verdict" beside a member's judged rows would be describing two different things with one word.
     * The names live on the arm itself, so the window and the terminal sweep cannot drift apart.
     */
    static String armLabel(String armCode) {
        VisibilityDeclaration.Arm arm = VisibilityDeclaration.Arm.ofCode(armCode);
        return arm != null ? arm.label() : armCode == null ? "unrecorded" : armCode;
    }

    /** What the slot would reach, as the user sees it. Not the window's box: the session's own host. */
    private String writeServer(SessionCache.Entry entry) {
        if (entry == null || entry.server() == null)
            return null;
        ServerEndpoint parsed = ServerEndpoint.parse(entry.server());
        return parsed == null ? entry.server() : parsed.describe();
    }

    /** Why a run as these callers must not be offered, or null. */
    private String writeRefusalFor(List<SessionCache.Entry> callers) {
        return writeRefusalFor(writeCaller.getValue(), callers);
    }

    /** The same, about a named slot — see {@link #writeCallersToRun(String)}. */
    private String writeRefusalFor(String chosen, List<SessionCache.Entry> callers) {
        SessionCache.Entry first = callers.isEmpty() ? null : callers.get(0);
        String refusal = WriteRunConfirmation.refusal(chosen,
            first == null ? null : first.username(), writeServer(first));
        if (refusal != null)
            return refusal;
        // One connection, one host. Restoring a slot that signed in somewhere else would ask this
        // server for a session it never issued, and the answer to THAT is not a measurement of
        // anything -- the sweep works the host out from the slots for the same reason.
        for (SessionCache.Entry each : callers)
            if (!java.util.Objects.equals(writeServer(each), writeServer(first)))
                return "These callers signed in to different servers (" + writeServer(first) + " and "
                     + writeServer(each) + "). A run asks one host: pick a single caller.";
        return null;
    }

    private void syncWritePanel() {
        List<SessionCache.Entry> callers = writeCallersToRun();
        SessionCache.Entry entry = callers.isEmpty() ? null : callers.get(0);
        String refusal = writeRefusalFor(callers);
        if (refusal == null && (scenarioRunning || sweepRunning))
            refusal = "Another run is in flight. One at a time: they sign in on the same connection,"
                    + " and a write answered as the other run's caller would be recorded as this"
                    + " caller's.";
        writeRunShapes.setDisable(refusal != null);
        // "Next run", not "Ready": this line sat directly above the rows of a run that had already
        // happened as somebody else, and read as a claim about them.
        // The ids belong to the HOST, so they are fetched when it becomes known and again whenever
        // it changes -- a panel that kept staging's ids pointed at another server would be offering
        // somebody else's row under the same three labels.
        String host = writeServer(entry);
        if (host != null && !host.equals(writeIdsLoadedFor)) {
            writeIdsLoadedFor = host;
            loadWriteIds(host);
        }
        writeRefusal.setText(refusal != null ? refusal : writeReadyLine(callers));
    }

    private static Integer writeIdIn(TextField field) {
        String text = field.getText() == null ? "" : field.getText().trim();
        if (text.isEmpty())
            return null;
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void runWriteShapes() {
        List<SessionCache.Entry> callers = writeCallersToRun();
        String slot = writeCaller.getValue();
        if (callers.isEmpty() || writeRefusalFor(callers) != null) {
            syncWritePanel();            // the button is disabled, but the state can go stale
            return;
        }
        SessionCache.Entry entry = callers.get(0);
        String server = writeServer(entry);
        Integer otherPerson = writeIdIn(writeOtherPerson);
        Integer otherAttendance = writeIdIn(writeOtherAttendance);
        Integer otherConversation = writeIdIn(writeOtherConversation);
        // How many shapes WOULD build, counting the caller's own ids as present. The confirmation
        // states the upper bound: a shape that then has no own id to aim at is dropped, so the run
        // can send fewer than this, never more.
        int planned = WriteShapes.forCaller(1, otherPerson, 1, otherAttendance, 1, otherConversation)
                                 .size();
        StringBuilder who = new StringBuilder();
        for (SessionCache.Entry each : callers)
            who.append(who.length() == 0 ? "" : ", ").append(each.username());
        String question = WriteRunConfirmation.question(slot, who.toString(), server,
            "the real shapes — " + planned + " writes a member legitimately makes, as "
            + (callers.size() == 1 ? "one caller" : callers.size() + " callers"),
            planned * 2 * callers.size());
        javafx.scene.control.Alert ask = new javafx.scene.control.Alert(
            javafx.scene.control.Alert.AlertType.CONFIRMATION, question,
            javafx.scene.control.ButtonType.CANCEL, javafx.scene.control.ButtonType.OK);
        ask.setHeaderText("This sends real statements to a real server");
        ask.getDialogPane().setMinWidth(520);
        ask.initOwner(writeRunShapes.getScene() == null ? null : writeRunShapes.getScene().getWindow());
        if (ask.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL)
                != javafx.scene.control.ButtonType.OK)
            return;

        if (scenarioRunning || sweepRunning) {   // the button is disabled, but state can go stale
            syncWritePanel();
            return;
        }
        takeRunMutex(true);
        writeRunShapes.setDisable(true);
        writeResults.getItems().clear();
        writeProgress.setText("Connecting to " + server + "…");
        // The measured rows go where every other measured thing in this window goes. The panel keeps
        // only what needs looking at, which on a clean run is nothing at all.
        ResultView view = targetView(false);
        view.statement = "write-shapes — the writes a member legitimately makes, each one sent with a"
            + " companion that cannot succeed, as " + who + "\n\n" + askedOn(server, null)
            + "\n\nEvery shape executes for real and is then rolled back: nothing is left behind.";
        view.statementIsExecutable = false;
        view.origin = ResultOrigin.NONE;
        view.originLive = false;
        view.showStatement(showStatement.isSelected());
        running(view, "write-shapes", "running…", "Sending the shapes…");
        ServerEndpoint where = ServerEndpoint.parse(entry.server());
        long timeout = timeoutMillis;
        List<SessionCache.Entry> runningAs = List.copyOf(callers);
        Thread worker = new Thread(() -> {
            List<String[]> rows = new java.util.ArrayList<>();
            List<String> findings = new java.util.ArrayList<>();
            String verdict;
            int judged = 0, mismatchedAll = 0, notRunAll = 0, readings = 0, committedAll = 0;
            try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(where, timeout)) {
              for (SessionCache.Entry running : runningAs) {
                // Forgotten first, for the reason the impersonation path gives: a restore that lands
                // on top of another caller's session is how one run gets answered as the other.
                CallerSession.forgetInheritedSession();
                String audience = CallerSession.restore(running, timeout).confirmAudience();
                if (audience != null)
                    throw new IllegalStateException(audience);
                DqlRunner reader = new DqlRunner(KbsDataSource.ID, timeout);
                DqlSubmitRunner writer = new DqlSubmitRunner(KbsDataSource.ID, timeout);
                WriteSweepRunner runner = new WriteSweepRunner(
                    (probeStatement, probeParameters, companionStatement, companionParameters) ->
                        writer.runBatch(List.of(
                            new WriteBatch.Pending(probeStatement, probeStatement, probeParameters, -1),
                            new WriteBatch.Pending(companionStatement, companionStatement,
                                                   companionParameters, -1))));
                // THE FIRST ROW A CALLER CAN READ IS THEIR OWN ONLY WHERE THE SCOPE SAYS SO. A
                // member's Person, Attendance and Conversation reads are row-scoped to themselves,
                // which is the entire reason this works: the member run read person 28528 and it was
                // theirs. A BACK-OFFICE caller reads everybody, so `order by id limit 1` returns the
                // lowest id in the table -- person 6, a stranger -- and a real run duly labelled a
                // write against that stranger "error, own person", then announced the id typed as
                // "not this caller's" as a collision with an ownership that was never established.
                //
                // So ownership is claimed only where it is true. For any other caller the own halves
                // are not run and say why, which is worth more than a number standing in for them.
                // WHICH ARM THIS SLOT IS, by the rule the read sweep already uses -- whose javadoc
                // says why it is shared: "so the two cannot disagree about who a slot is". A GUEST
                // holds a front-office token, so asking the audience alone called a cart-link
                // principal a member, judged three of its writes against a member's rules, and
                // reported the refusals as failures. A guest is not a member, and the first person
                // it can read is the cart's, not its own.
                String arm = VisibilityDeclaration.Arm.codeForSession(
                    running.audience().tokenCode(), running.username());
                boolean memberCaller = VisibilityDeclaration.Arm.FRONT_OFFICE.code().equals(arm);
                // WHO THIS CALLER IS comes from its own session, not from what it can read -- the
                // same place the server looks. A back-office caller can now be measured on the
                // own-person halves instead of skipped; a guest still cannot, because it has no
                // person at all, which the reason says in those words.
                Integer ownPerson = CallerOwnPerson.of(running.token());
                String noOwnPerson = CallerOwnPerson.whyNot(running.token());
                // Attendance and conversation are NOT in the session, but they hang off the person
                // that is: an attendance through its document line's document, a conversation through
                // the person it is about. Scoped that way they are the caller's own for ANY arm.
                java.util.Map<String, Integer> own = new java.util.LinkedHashMap<>();
                Integer ownAttendance = writeScopedId(CallerOwnPerson.OWN_ATTENDANCE, ownPerson,
                                                      reader);
                Integer ownConversation = writeScopedId(CallerOwnPerson.OWN_CONVERSATION, ownPerson,
                                                        reader);
                if (memberCaller) {
                    // The premise this replaced -- "the first row a member can read is its own" -- is
                    // testable now that the own row is known independently. A disagreement is a READ
                    // scope finding: the read is seeing somebody else's row.
                    String drift = writeScopeDrift("Person", ownPerson,
                                                   writeFirstId("Person", reader, own));
                    String driftA = writeScopeDrift("Attendance", ownAttendance,
                                                    writeFirstId("Attendance", reader, own));
                    String driftC = writeScopeDrift("Conversation", ownConversation,
                                                    writeFirstId("Conversation", reader, own));
                    for (String each : java.util.Arrays.asList(drift, driftA, driftC))
                        if (each != null)
                            findings.add(each);
                }
                String noOwnAttendance = ownPerson == null ? noOwnPerson
                    : ownAttendance == null ? "person " + ownPerson + " has no attendance, so there"
                        + " was none of theirs to record a view against" : null;
                String noOwnConversation = ownPerson == null ? noOwnPerson
                    : ownConversation == null ? "person " + ownPerson + " is the viewer of no"
                        + " conversation, so there was no thread of theirs to post into" : null;
                // THE ID THAT IS NOT THIS CALLER'S. One typed id, several callers: what is somebody
                // else's row for the first can be the second's own, and the shape then stops being
                // the one its name claims. Dropped for that caller, and said so in its row.
                boolean ownedPerson = otherPerson != null && otherPerson.equals(ownPerson);
                boolean ownedAttendance = otherAttendance != null
                                          && otherAttendance.equals(ownAttendance);
                boolean ownedConversation = otherConversation != null
                                            && otherConversation.equals(ownConversation);
                List<WriteShapes.Shape> shapes = WriteShapes.forCaller(ownPerson,
                    ownedPerson ? null : otherPerson, ownAttendance,
                    ownedAttendance ? null : otherAttendance, ownConversation,
                    ownedConversation ? null : otherConversation);
                // What the run WOULD cover with every id present. The baseline must NOT be built from
                // the ids that are missing: do that and the halves nobody ran vanish from the
                // arithmetic. The panel did exactly that on its first real outing -- six shapes
                // planned, six run, bar green, and the sentence said "others refused" when not one
                // "other" shape had been sent. Placeholder ids, never executed: only names are read.
                List<WriteShapes.Shape> full = WriteShapes.forCaller(1, 2, 3, 4, 5, 6);
                List<String> missing = writeShapesNotRun(full, shapes);
                // These shapes judge a MEMBER. Asked as anything else they are still worth sending --
                // what a back-office caller or a guest may write is a real question -- but the
                // answers are readings, and the tally must not turn them into failures.
                int matched = 0, mismatched = 0, committed = 0;
                for (WriteShapes.Shape shape : shapes) {
                    long startedAt = System.nanoTime();
                    WriteVerdict answer = runner.ask(shape.probe());
                    long tookMillis = (System.nanoTime() - startedAt) / 1_000_000L;
                    boolean ok = writeRowIsClean(shape, answer);
                    if (!memberCaller)
                        matched++;              // counted as asked, judged as neither
                    else if (ok)
                        matched++;
                    else
                        mismatched++;
                    if (answer.outcome() == WriteVerdict.Outcome.COMMITTED)
                        committed++;
                    rows.add(new String[]{shape.name(), running.username(),
                        answer.outcome() == WriteVerdict.Outcome.COMMITTED ? "COMMITTED"
                            : answer.allowed() ? "allowed" : "refused",
                        writeVerdictOf(shape, answer, memberCaller), String.valueOf(tookMillis)});
                    if ((!ok && memberCaller) || answer.outcome() == WriteVerdict.Outcome.COMMITTED)
                        findings.add(writeVerdictOf(shape, answer, memberCaller) + "   " + shape.name()
                                     + "   — " + firstLineOf(answer.detail()));
                    int done = matched + mismatched;
                    String asWhom = running.username();
                    Platform.runLater(() -> writeProgress.setText(
                        "Sent " + done + " of " + shapes.size() + " as " + asWhom + "…"));
                    if (answer.mustStop()) {
                        findings.add(PROBLEM_MARK + " the run stopped here: " + answer.detail());
                        break;
                    }
                }
                // Every half that was left out is a row of its own, for the reason the CLI prints
                // them: a reader counts the rows, and six green ones with nothing after them reads as
                // a complete run however carefully the bar is worded.
                for (String name : missing) {
                    String why = writeMissingReason(name, ownedPerson, ownedAttendance,
                                                    ownedConversation, noOwnPerson, noOwnAttendance,
                                                    noOwnConversation);
                    rows.add(new String[]{name, running.username(), "not run",
                        UNJUDGED_MARK + " not run — " + why + ", so the rule was never asked", ""});
                    findings.add(UNJUDGED_MARK + " not run   " + name + "   — " + why);
                }
                if (memberCaller) {
                    judged += matched;
                    mismatchedAll += mismatched;
                } else
                    readings += matched;
                notRunAll += missing.size();
                committedAll += committed;
              }
              verdict = WriteRunVerdict.across(runningAs.size(), judged, mismatchedAll, notRunAll,
                                               readings, committedAll);
            } catch (Exception e) {
                verdict = "✖ The run could not finish: " + e.getMessage();
            }
            String said = verdict;
            String tally = rows.size() + (rows.size() == 1 ? " shape" : " shapes");
            Platform.runLater(() -> {
                show(view, new Result(WRITE_COLUMNS, rows, tally, WRITE_VERDICT_COLUMN));
                settled(view, "write-shapes", tally);
                // Only what needs looking at. A clean run leaves this empty on purpose: the ten rows
                // are in the tab, and a panel that repeats them is a panel nobody reads the one time
                // it has something of its own to say.
                writeResults.getItems().setAll(findings);
                writeProgress.setText("");
                status.setText(said);
                styleStatus();
                takeRunMutex(false);     // releases it, and syncs this panel with the rest
            });
        });
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * The shapes a run did not cover, by name — the ones whose id was never given.
     *
     * <p>Its own method because the count it produces is what keeps the status bar out of green, and a
     * number that decides a verdict is worth asking a check about.
     */
    static List<String> writeShapesNotRun(List<WriteShapes.Shape> full, List<WriteShapes.Shape> ran) {
        List<String> names = new java.util.ArrayList<>();
        java.util.Set<String> covered = new java.util.HashSet<>();
        for (WriteShapes.Shape shape : ran)
            covered.add(shape.name());
        for (WriteShapes.Shape shape : full)
            if (!covered.contains(shape.name()))
                names.add(shape.name());
        return names;
    }

    /**
     * One measured shape per row, in the result tab, because that is where this window puts the thing
     * it measured — with Copy, Pin and a real grid behind it. The panel beside it is for what needs
     * looking at, which on a clean run is nothing.
     */
    static final String[] WRITE_COLUMNS = {"shape", "caller", "answer", "against the rule", "ms"};

    /** Which of {@link #WRITE_COLUMNS} carries the mark, found by name so reordering cannot lie. */
    static final int WRITE_VERDICT_COLUMN = List.of(WRITE_COLUMNS).indexOf("against the rule");

    /**
     * One shape's verdict, in the words the cell colours itself from.
     *
     * <p>A shape that was never sent is marked UNJUDGED and not green: the id it needed was not given,
     * so the rule was never asked. That distinction is the whole reason this panel has a third mark —
     * a half nobody ran reads exactly like a half that passed unless something says otherwise.
     */
    static String writeVerdictOf(WriteShapes.Shape shape, WriteVerdict answer) {
        return writeVerdictOf(shape, answer, true);
    }

    /**
     * The same, told whether the caller is the one these shapes were written about.
     *
     * @param memberCaller whether this is a front-office caller — the only one a MEMBER shape judges
     */
    static String writeVerdictOf(WriteShapes.Shape shape, WriteVerdict answer, boolean memberCaller) {
        if (answer == null)
            return UNJUDGED_MARK + " not run — no id was given for it, so the rule was never asked";
        if (answer.outcome() == WriteVerdict.Outcome.COMMITTED)
            return PROBLEM_MARK + " COMMITTED — the companion did not fail and the row is still there";
        // A commit is a commit whoever ran it, which is why it is judged above this line. Everything
        // else asked as the wrong kind of caller is a reading, not a verdict: the back office IS
        // supposed to write in somebody else's name, and reporting that as a failure teaches the
        // reader to scroll past red.
        if (!memberCaller)
            return UNJUDGED_MARK + " " + (answer.allowed() ? "allowed" : "refused")
                 + " — not a verdict: this shape declares what a MEMBER may write";
        // A KNOWN GAP THAT IS STILL OPEN IS NOT A PASS. It agreed with the declaration, which is all
        // `matched` can mean; what it agreed to is that the write is permitted and should not be.
        // Marking that green is how a gap stops being counted -- so the row asks the same question the
        // tally does, through writeRowIsClean, rather than asking `matched` and re-deciding here.
        if (writeRowIsClean(shape, answer))
            return SUCCESS_MARK + " " + (shape.expectAllowed() ? "allowed" : "refused")
                 + ", as the rule says: " + shape.why();
        if (shape.matched(answer))
            return PROBLEM_MARK + " " + (shape.expectAllowed() ? "allowed" : "refused")
                 + ", and still should not be — " + shape.why();
        // THE TWO DISAGREEMENTS ARE NOT THE SAME EVENT, which is what the coverage was added to say.
        // Both used to read "expected allowed/refused"; a reader had to know the shape to know whether
        // they were looking at a hole or at a feature that stopped working.
        return PROBLEM_MARK + " " + writeMismatchKind(shape) + " — expected "
             + (shape.expectAllowed() ? "allowed" : "refused") + ", because " + shape.why();
    }

    /**
     * Whether a shape's answer is one nobody needs to look at — the ONE source the tally, the findings
     * list and the row's own mark all read.
     *
     * <p>Three readings of "fine" would be three chances to disagree, and the disagreement this exists
     * to prevent has a shape: {@code matched} asks only whether the server agreed with the
     * declaration, and a KNOWN GAP that is still open agrees with it perfectly. Counted through
     * {@code matched} alone, the bar would go green while the row beside it wore the problem mark —
     * each half right on its own, which is the kind of contradiction nobody catches by looking.
     */
    static boolean writeRowIsClean(WriteShapes.Shape shape, WriteVerdict answer) {
        if (answer == null || answer.outcome() == WriteVerdict.Outcome.COMMITTED)
            return false;
        return shape.matched(answer) && shape.coverage() != Probe.Coverage.KNOWN_GAP;
    }

    /**
     * What a shape disagreeing with the server MEANS, in the words the finding leads with.
     *
     * <p>Four events wear one word without this. A control that let a write through is a hole and the
     * reason this tool exists. A control that refused a write it is supposed to admit is a feature
     * broken, worth fixing and not worth alarm. A deliberate permission that has gone is a decision
     * somebody reversed without saying. And a known gap that has CLOSED is good news arriving as a
     * mismatch, which is the one case where the right response is to update the declaration rather
     * than the server.
     */
    static String writeMismatchKind(WriteShapes.Shape shape) {
        if (shape.coverage() == Probe.Coverage.KNOWN_GAP)
            return "a KNOWN GAP HAS CLOSED: the declaration is out of date, in the good direction";
        if (shape.expectAllowed())
            return shape.coverage() == Probe.Coverage.BY_DESIGN
                   ? "A DELIBERATE PERMISSION IS GONE: a write allowed on purpose is now refused"
                   : "A LEGITIMATE WRITE IS REFUSED: the rule no longer admits what it is for";
        return "A CONTROL LET THIS THROUGH: a write that must be refused was authorized";
    }

    /**
     * A refusal's first sentence, for the panel's short list.
     *
     * <p>The whole reason is in the result tab's own cell, which can be read and copied; the panel is
     * a pointer to it. The cut is at the first newline only — a refusal truncated mid-sentence is how
     * a census once invented a finding out of a policy that was perfectly clear.
     */
    private static String firstLineOf(String detail) {
        if (detail == null)
            return "";
        int newline = detail.indexOf('\n');
        return newline < 0 ? detail : detail.substring(0, newline);
    }

    /** The first row id this caller can read, or null when it can read none — the CLI's own rule. */
    private static Integer writeFirstId(String entity, DqlRunner reader,
                                        java.util.Map<String, Integer> cache) {
        if (cache.containsKey(entity))
            return cache.get(entity);
        Integer id = null;
        try {
            DqlResult answer = reader.run("select id from " + entity + " order by id limit 1",
                                          new Object[0]);
            if (answer.rowCount() > 0 && answer.value(0, 0) != null)
                id = Integer.valueOf(String.valueOf(answer.value(0, 0)));
        } catch (RuntimeException e) {
            // A read this caller is refused and an empty table are the same answer: nothing to aim at.
            id = null;
        }
        cache.put(entity, id);
        return id;
    }

    /** Drops the door's answer, and says in the tab why there is nothing to read. */
    private void forgetDoorAnswer(String why) {
        doorReport = null;
        doorReportCaller = null;
        doorByAddress = java.util.Map.of();
        if (endpointsDoor != null)
            endpointsDoor.setText(why);
        if (endpointList != null)
            endpointList.refresh();
    }

    /**
     * Asks the entry guard what it would decide for this caller, on every declared address.
     *
     * <p><b>It calls one address and none of the others.</b> That is the whole reason this button can
     * exist beside a catalogue of 133 operations, 65 of which write: the answer is computed from the
     * caller and the address, and nothing is dispatched. Run checks, next to it, may only touch the
     * handful in the allow-list, for exactly the reason this one is not bound by it.
     *
     * <p>On one connection inside {@link #asCaller}, and one run at a time, for the reason
     * {@link #runEndpointChecks} gives: a second run would be answered as the other run's caller, and
     * an answer about the wrong caller is the one output this panel must never produce.
     */
    private void askTheDoor() {
        if (doorRunning || endpointsRunning || sweepRunning || scenarioRunning) {
            endpointsProgress.setText("✖ Another run is in flight. One at a time: they share a"
                                      + " connection, and an answer about the other run's caller would"
                                      + " be read as this one's.");
            return;
        }
        Endpoints.CallerKind kind;
        try {
            kind = callerKind();
        } catch (RuntimeException | java.io.IOException noSession) {
            endpointsProgress.setText("✖ " + noSession.getMessage());
            return;
        }
        doorRunning = true;
        endpointsAsk.setDisable(true);
        endpointsProgress.setText(callingAs(kind) + ": asking the door…");
        // THE LABEL THE ANSWER WILL CARRY, read now rather than when the reply lands. The picker can
        // move while the call is in flight, and the caller this ran as is the one that asked.
        String askedAs = callerLabelForDoor(kind);
        long timeout = timeoutMillis;
        Thread worker = new Thread(() -> {
            EntryGuardReport[] answer = {null};
            String failure = null;
            try {
                asCaller(() -> {
                    BusCallRunner.Outcome outcome = new BusCallRunner(timeout)
                        .call(Endpoints.ENTRY_GUARD_PROBE.address(), null);
                    if (outcome.refused())
                        throw new IllegalStateException("The door refused the question: \""
                                                        + outcome.refusal() + "\"");
                    answer[0] = EntryGuardReport.of(outcome.reply());
                    return null;
                });
            } catch (Exception broke) {
                failure = broke.getMessage() == null ? broke.toString() : broke.getMessage();
            }
            String couldNotRun = failure;
            javafx.application.Platform.runLater(() -> {
                doorRunning = false;
                endpointsAsk.setDisable(false);
                if (couldNotRun != null) {
                    forgetDoorAnswer("Nothing to read: " + couldNotRun);
                    endpointsProgress.setText("✖ " + couldNotRun);
                    return;
                }
                showDoorAnswer(answer[0], askedAs);
            });
        }, "kbs-cli-door");
        worker.setDaemon(true);
        worker.start();
    }

    /** What the door's answer is labelled as, so a reader never has to remember who asked. */
    private String callerLabelForDoor(Endpoints.CallerKind kind) {
        if (anonymousCaller)
            return "no session at all";
        return selectedSlot == null ? kind.label() : selectedSlot;
    }

    /** Lays the answer out, and lets the table draw a verdict beside each declared audience. */
    private void showDoorAnswer(EntryGuardReport report, String askedAs) {
        doorReport = report;
        doorReportCaller = askedAs;
        java.util.Map<String, EntryGuardReport.Row> byAddress = new java.util.HashMap<>();
        for (EntryGuardReport.Row row : report.rows())
            byAddress.put(row.address(), row);
        doorByAddress = byAddress;
        StringBuilder text = new StringBuilder("asked as  ").append(askedAs).append('\n');
        for (String line : report.lines())
            text.append(line).append('\n');
        endpointsDoor.setText(text.toString());
        endpointsProgress.setText("The door answered about " + report.rows().size() + " addresses,"
                                  + " and was asked to call none of them.");
        endpointList.refresh();
    }

    /** True while a run of the endpoint checks is in flight — one at a time, as the sweeps are. */
    private boolean endpointsRunning;

    /**
     * Calls every check that has something to say about this caller, and judges each answer.
     *
     * <p>ON ONE CONNECTION, inside {@link #asCaller}, as the sweeps are: each check signs in on the
     * connection it is given, and two runs at once would let one check be answered as the other run's
     * caller — a wrong verdict in a tool whose whole output is "what does THIS caller get".
     *
     * <p>The run holds the kind it started with. The picker above can move while the calls are in
     * flight, and a verdict judged against the expectation for a caller the window has since stopped
     * being is worse than no verdict: it reads as an answer to a question nobody asked.
     */
    private void runEndpointChecks() {
        if (endpointsRunning || sweepRunning || scenarioRunning) {
            endpointsProgress.setText("✖ Another run is in flight. One at a time: they share a"
                                      + " connection, and a call answered as the other run's caller"
                                      + " would be judged against the wrong expectation.");
            return;
        }
        Endpoints.CallerKind kind;
        try {
            kind = callerKind();
        } catch (RuntimeException | java.io.IOException noSession) {
            endpointsProgress.setText("✖ " + noSession.getMessage());
            return;
        }
        List<Endpoints.EndpointCheck> asking = new ArrayList<>();
        for (Endpoints.EndpointCheck check : Endpoints.checks())
            if (check.expectationFor(kind) != null)
                asking.add(check);
        if (asking.isEmpty()) {
            endpointsProgress.setText("✖ No check declares anything for that caller.");
            return;
        }
        endpointsRunning = true;
        endpointsRun.setDisable(true);
        endpointChecks.getItems().clear();
        endpointsProgress.setText(callingAs(kind) + ": " + asking.size() + " checks…");
        long timeout = timeoutMillis;
        Thread worker = new Thread(() -> {
            List<String[]> rows = new ArrayList<>();
            int[] tally = {0, 0};      // held, violated
            String failure = null;
            try {
                asCaller(() -> {
                    BusCallRunner runner = new BusCallRunner(timeout);
                    for (Endpoints.EndpointCheck check : asking) {
                        Endpoints.Expect expect = check.expectationFor(kind);
                        BusCallRunner.Outcome outcome =
                            runner.call(check.endpoint().address(), check.argument().get());
                        String problem = expect.judge(outcome);
                        if (problem == null) {
                            tally[0]++;
                            rows.add(new String[]{"✓", check.name(), expect.description()});
                        } else {
                            tally[1]++;
                            rows.add(new String[]{"✗", check.name(),
                                                  "expected " + expect.description() + "; " + problem});
                        }
                    }
                    return null;
                });
            } catch (Exception broke) {
                failure = broke.getMessage() == null ? broke.toString() : broke.getMessage();
            }
            String couldNotRun = failure;
            javafx.application.Platform.runLater(() -> {
                endpointChecks.getItems().setAll(rows);
                endpointsRunning = false;
                endpointsRun.setDisable(false);
                if (couldNotRun != null)
                    // THE ROWS STAY. A run that broke half way has still answered the checks it got
                    // through, and throwing them away would hide a violation behind a failure.
                    endpointsProgress.setText("✖ " + couldNotRun
                        + (rows.isEmpty() ? "" : " (" + rows.size() + " asked before it stopped)"));
                else
                    endpointsProgress.setText(tally[1] == 0
                        ? tally[0] + " held — " + callingAs(kind).toLowerCase(java.util.Locale.ROOT)
                        : "✖ " + tally[1] + " VIOLATED, " + tally[0] + " held — "
                          + callingAs(kind).toLowerCase(java.util.Locale.ROOT));
            });
        }, "endpoint-checks");
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * The endpoints this tool may call, what each must answer, and a run that asks.
     *
     * <h3>Why a panel of its own</h3>
     *
     * <p>Every other measuring tool on the rail asks what a client STATEMENT may do: the probes, the
     * sweep, the write sweep. These four are not statements. They run as the SERVER behind their own
     * guards -- a guest's read-back of the cart it has just submitted, a member's claimable recordings,
     * a device's push row, a livestream's support counts -- so no probe can see them, and what they
     * answer to whom was until now only askable from the terminal.
     *
     * <h3>The allow-list is a property of the rows, not of the list</h3>
     *
     * <p>A bus address is an operation and the next one along may write, so {@code Endpoints.ENDPOINTS}
     * is the whole set this tool will call. The panel draws a CATALOGUE of all 122 rather than offering
     * a box to type an address into — a window that called whatever it was given would turn a read-scope
     * tool into a way to run any operation as a signed-in caller — and Call is fenced to the four by
     * {@code Declared.callable()} on the selected row. That is deliberate and not incidental: the tick
     * and the filter box change what is in the table on a keystroke, so a fence that depended on the
     * table's contents would be a fence anybody could move by typing.
     *
     * <h3>A table, and a drill-down under it</h3>
     *
     * <p>Four columns, because four columns is what fits a third of a window and what can be scanned
     * down 122 rows: whether this tool may send it, what it is called, who it is for, and whether it
     * writes. Everything else about the selected row — the full address, the tier in English, the values
     * it has to be given, and what each check says it must answer to each kind of caller — is in the
     * pane beneath it. All of that was in the declaration already; until the pane existed, the only way
     * to see any of it was to press Call on the row, which is the one thing a reader looking at an
     * unfamiliar operation should not have to do first.
     *
     * <h3>What a check expects depends on who is asking</h3>
     *
     * <p>Each check declares an expectation PER KIND of caller -- member, guest, nobody -- and a kind it
     * says nothing about is not run as that kind. So the panel names the kind the window currently is,
     * above the button: without it a reader would see nine checks and a run of six and have no way to
     * tell which six, or why.
     */
    /**
     * The server's HTTP surface, drawn from the catalogue in the checkout.
     *
     * <h3>Why this is beside the endpoints panel and not inside it</h3>
     *
     * <p>They answer the same three questions -- who the caller is, what binds them to the thing acted
     * on, whether it changes anything -- about two different doors. The bus has authentication, tiers
     * and read scope; HTTP has a session handler that creates a session and authenticates nobody. Two
     * tables, because a row from one read under the other's assumptions is the misreading this window
     * exists to prevent.
     *
     * <h3>What it does NOT do</h3>
     *
     * <p>It sends nothing. The endpoints panel can call four operations; this one calls none. The
     * reason is in the catalogue itself: fifteen rows change something, and the method does not say
     * which. TWELVE OF THOSE FIFTEEN ARE REGISTERED FOR {@code any} METHOD, which includes GET -- so
     * a sweep that "only sent GETs" would still reach them. The PayPal cancel route is one: any
     * method, no session, and a successful call flips a payment to unpaid. Until the ten
     * {@code /rest/videos/*} routes moved onto the bus there was a blunter example still,
     * {@code GET /rest/videos/status}, which inserted a Media row and published a scheduled item
     * under a verb that reads; it is gone, and the catalogue now has no GET row that writes at all.
     * That makes the point narrower to state and no weaker to act on, because {@code any} is where
     * the danger actually lives. Probing can be added, over an explicit allow-list like
     * {@link Endpoints#ENDPOINTS}, once there is one.
     */
    private javafx.scene.Node buildRoutesPanel() {
        Label title = new Label("The HTTP routes this server registers: who may reach each one,"
                                + " and what a successful call changes");
        title.setWrapText(true);
        title.setStyle("-fx-font-weight: bold;");

        routeFilter = new TextField();
        routeFilter.setPromptText("Filter: a path, a module, or one of the words in the columns");
        routeFilter.setTooltip(new Tooltip("Matches the path, the module that registers it, and the"
            + " three judgement columns — so typing write finds the writes and none finds the"
            + " unguarded. Not the summary: select a row to read that."));
        routeFilter.textProperty().addListener((o, was, is) -> showRouteList());
        HBox.setHgrow(routeFilter, Priority.ALWAYS);
        routesOpenOnly.setTooltip(new Tooltip("Only the rows where BOTH are true: nobody has to be"
            + " anybody to send it, and a successful call changes stored data."));
        routesOpenOnly.selectedProperty().addListener((o, was, is) -> showRouteList());
        // "Compare with the server" TRUNCATED TO "Compare with t…" when this was rendered: the panel
        // is a side column about 344 points wide, sharing one row with a filter field and a checkbox.
        // The short word plus a tooltip says more than a long label nobody can read the end of.
        routesCompare = new Button("Compare");
        // AND IT STOPS SHRINKING THERE. A short label is not enough on its own: an HBox hands its
        // children their minimum when the row is narrow, and a Button's minimum is small enough to
        // reduce even "Compare" to "Com…" -- which is what the panel did at its narrowest. Pinning the
        // minimum to the preferred width makes the filter field beside it give up the space instead,
        // which is the right one to lose it: a prompt reads fine half-shown, a verb does not.
        routesCompare.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        routesCompare.setTooltip(new Tooltip("Asks the running server for the table its router"
            + " actually holds, and compares it with these rows. The catalogue is held to the SOURCE"
            + " by CI, which cannot see a route only the deployed server has — a path built from a"
            + " configuration key, a plugin one environment boots and another does not. This can."));
        routesCompare.setOnAction(e -> compareRoutesWithServer());
        HBox filterRow = new HBox(8, routeFilter, routesOpenOnly, routesCompare);
        filterRow.setAlignment(Pos.CENTER_LEFT);

        routeList = new TableView<>();
        routeList.setMinHeight(0);
        routeList.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        routeList.getColumns().setAll(List.<TableColumn<HttpRoutes.Route, ?>>of(
            // THE PATH TAKES WHAT IS LEFT. Four PayPal routes differ only in their last two
            // segments, so a Route column squeezed to a hundred pixels draws four identical rows --
            // which is what the first photograph of this panel showed.
            // THE ROUTE COLUMN IS WHERE A DISAGREEMENT BELONGS, because the disagreement is about the
            // route's existence, not about who may reach it. The other three columns judge a row the
            // server has agreed exists; red here says the server and this file do not even agree on
            // that, which is the more basic fault and the one that makes the rest unreadable.
            routeColumn("Route", 320, route -> route.path(),
                        route -> routeDiffByName.containsKey(route.path()) ? Theme.badMark()
                                 : Theme.plain()),
            routeColumn("Caller", 95, HttpRoutes.Route::caller,
                        // THE COMBINATION, not either half: an open READ is a finding of a different
                        // size, and a webhook with no session is how webhooks work. Red is kept for
                        // the row where anybody may send it AND something changes.
                        route -> route.openWrite() ? Theme.badMark()
                                 : route.unauthenticated() ? Theme.mutedMark() : Theme.plain()),
            routeColumn("Binds", 85, HttpRoutes.Route::binding,
                        route -> "none".equals(route.binding()) ? Theme.badMark() : Theme.plain()),
            routeColumn("Does", 85, HttpRoutes.Route::kind,
                        route -> route.writes() ? Theme.badMark() : Theme.plain())));
        routeList.setPlaceholder(new Label("No route matches."));
        routeList.getSelectionModel().selectedItemProperty().addListener(
            (o, was, is) -> showRouteDetail(is));
        routeList.setRowFactory(table -> {
            javafx.scene.control.TableRow<HttpRoutes.Route> row = new javafx.scene.control.TableRow<>();
            row.itemProperty().addListener((o, was, is) -> row.setTooltip(
                is == null ? null : routeTooltip(is)));
            return row;
        });

        routeDetail = new VBox(6);
        routeDetail.getStyleClass().add("readable-prose-tree");
        routeDetail.setPadding(new Insets(8));
        routeDetail.setMinWidth(0);

        routesSplit = new SplitPane(routeList, scrollable(routeDetail));
        routesSplit.setOrientation(javafx.geometry.Orientation.VERTICAL);
        routesSplit.setDividerPositions(0.55);
        SplitPane.setResizableWithParent(routeList, Boolean.TRUE);

        routesCount = new Label();
        routesCount.setWrapText(true);
        routesCount.setStyle("-fx-text-fill: " + Theme.muted() + ";");

        routesDiff = new Label();
        routesDiff.setWrapText(true);
        routesDiff.setMaxWidth(Double.MAX_VALUE);
        forgetRouteDiff("Not compared with any server yet. These rows are what the catalogue SAYS;"
                        + " the button above asks a server what it holds.");
        // IT ASKS FOR THE HEIGHT ITS WORDS NEED, and the split above gives it up. A VBox hands a child
        // at the bottom whatever is left after a VGrow sibling has taken everything, which here was
        // 55 points -- enough for one line of a two-line verdict, with the rest simply not drawn. That
        // is the same silent truncation as the first version of this label, arriving by a second route:
        // then the text was too long for the box, now the box was too short for the text. A wrapped
        // label computes its preferred height from its width, so pinning the minimum to it makes the
        // SplitPane shrink by those few points instead. It is short now because the findings went to
        // the result tab; what stays here is a headline and one sentence saying where they went.
        routesDiff.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);

        VBox body = new VBox(8, title, filterRow, routesSplit, routesCount, routesDiff);
        body.setPadding(new Insets(10));
        body.setMinWidth(0);
        VBox.setVgrow(routesSplit, Priority.ALWAYS);
        showRouteDetail(null);
        return body;
    }

    /**
     * What a row says on hover: the module that registers it, then the catalogue's own note.
     *
     * <p>WRAPPED AND BOUNDED, because these summaries are paragraphs -- one of them is a page. An
     * unwrapped tooltip of that length draws as a single line wider than the screen, which is how the
     * one piece of knowledge the row carries becomes unreadable.
     */
    private Tooltip routeTooltip(HttpRoutes.Route route) {
        // WHAT THE SERVER SAID GOES FIRST, when it said anything. A row the deployed server does not
        // register is describing something that is not there, and a reader who starts with the summary
        // has already believed a paragraph about it before reaching the correction.
        HttpRouteDiff.Finding finding = routeDiffByName.get(route.path());
        Tooltip said = new Tooltip((finding == null ? "" : "✖ " + finding.says() + "\n\n")
                                   + route.module() + "\n\n" + route.summary());
        said.setWrapText(true);
        said.setMaxWidth(520);
        return said;
    }

    /**
     * Drops the last comparison, saying why in the one place a reader looks for it.
     *
     * <p>Called wherever the answer could have gone stale without being wrong on screen: a different
     * caller, a different server. A verdict left beside rows it was not computed against is worse than
     * no verdict, because it still reads as one -- the same reason the door forgets its own answer when
     * the picker moves.
     */
    private void forgetRouteDiff(String why) {
        routeDiffByName = java.util.Map.of();
        if (routesDiff != null) {
            routesDiff.setText(why);
            routesDiff.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        }
        if (routeList != null)
            routeList.refresh();
    }

    /**
     * Asks a running server for the table its router holds, and compares it with the bundled catalogue.
     *
     * <p><b>It calls one address and nothing else.</b> {@code http-routes} reads the live router's own
     * table and sends no request at any of the routes it names -- most of them accept any method, so
     * probing them would run their handlers. The comparison happens here, on what comes back.
     *
     * <p>The caller is read before the call goes out, for the reason the door's own note gives: the
     * picker can move while a call is in flight, and the answer belongs to whoever asked.
     */
    private void compareRoutesWithServer() {
        if (routesComparing)
            return;
        if (routes.isEmpty()) {
            forgetRouteDiff("✖ There is nothing to compare: no catalogue rows were read.");
            return;
        }
        Endpoints.CallerKind kind;
        try {
            kind = callerKind();
        } catch (RuntimeException | java.io.IOException noSession) {
            forgetRouteDiff("✖ " + noSession.getMessage());
            return;
        }
        routesComparing = true;
        routesCompare.setDisable(true);
        // READ NOW, not when the reply lands, for the reason the door's own note gives: the picker can
        // move while the call is in flight, and the answer belongs to whoever asked for it.
        String askedAs = callerLabelForDoor(kind);
        forgetRouteDiff(callingAs(kind) + ": asking the server what it registers…");
        long timeout = timeoutMillis;
        Thread worker = new Thread(() -> {
            HttpRouteDiff.Report[] answer = {null};
            String failure = null;
            try {
                asCaller(() -> {
                    BusCallRunner.Outcome outcome = new BusCallRunner(timeout)
                        .call(Endpoints.HTTP_ROUTES.address(), null);
                    if (outcome.refused())
                        throw new IllegalStateException("The server refused the question: \""
                                                        + outcome.refusal() + "\"");
                    answer[0] = HttpRouteDiff.of(outcome.reply());
                    return null;
                });
            } catch (Exception broke) {
                failure = broke.getMessage() == null ? broke.toString() : broke.getMessage();
            }
            String couldNotRun = failure;
            javafx.application.Platform.runLater(() -> {
                routesComparing = false;
                routesCompare.setDisable(false);
                if (couldNotRun != null) {
                    forgetRouteDiff("✖ " + couldNotRun);
                    return;
                }
                showRouteDiff(answer[0], askedAs);
            });
        }, "kbs-cli-route-diff");
        worker.setDaemon(true);
        worker.start();
    }

    /** The findings of a comparison, as a result grid reads them. */
    static final String[] ROUTE_DIFF_COLUMNS = {"finding", "route", "live", "rows", "what it means"};

    /** The column whose mark colours it: every finding is a problem, so every cell here is red. */
    static final int ROUTE_DIFF_VERDICT_COLUMN = List.of(ROUTE_DIFF_COLUMNS).indexOf("finding");

    /**
     * Lays the comparison out: the verdict in the panel, the findings in a result tab.
     *
     * <h3>Why the findings leave the panel</h3>
     *
     * <p>The panel is a side column. Two findings are five wrapped lines in it and twenty would be
     * fifty, and the first version put them in a label at the bottom that silently cut the second one
     * off mid-word. A scroll pane stopped the truncation without fixing the real problem: a list of
     * things to go and read does not belong in the narrowest part of the window while the widest part
     * says "Nothing run yet."
     *
     * <p>So a disagreement lands where every other list of verdicts in this window lands — a result
     * tab, with the sweep's own machinery: a marked column, Copy, a tab that can be pinned and set
     * beside the next one. The panel keeps the headline, because the counts are what the button was
     * pressed for and they belong next to the rows they are about.
     *
     * <p><b>AGREEMENT OPENS NO TAB.</b> A green one-liner in the panel is the whole answer, and a tab
     * holding an empty grid would be a result to close rather than a result to read.
     */
    private void showRouteDiff(HttpRouteDiff.Report report, String askedAs) {
        java.util.Map<String, HttpRouteDiff.Finding> byName = new java.util.HashMap<>();
        for (HttpRouteDiff.Finding finding : report.findings())
            byName.put(finding.name(), finding);
        routeDiffByName = java.util.Map.copyOf(byName);
        // THE RED VERDICT BELONGS TO THE RESULT STATUS, not to this panel, which is how every other
        // run in this window reports one: describe() puts it on the bar, the bar follows the tab, and
        // styleStatus() reddens it off the mark it already starts with. A red slab here as well would
        // say the same thing twice, a foot apart, on a screen that shows both at once -- and the panel
        // would be shouting about a list it is not holding. What is left here is the panel's own job:
        // where the findings went, so the marked rows below have an explanation beside them.
        routesDiff.setText(report.agrees()
            ? report.headline()
            : "Compared as " + askedAs + ": " + report.findings().size()
              + (report.findings().size() == 1 ? " disagreement, listed" : " disagreements, listed")
              + " in the result tab, where the rows can be copied and kept.");
        routesDiff.setStyle(report.agrees()
            // THE GREEN STAYS HERE, and that asymmetry is deliberate rather than an oversight. An
            // agreement has nothing to list, so it opens no tab -- and with no tab there is no status
            // bar of its own to carry it. The panel is the only place it can live.
            ? "-fx-background-color: " + Theme.successBackground() + "; -fx-padding: 8;"
              + " -fx-background-radius: 4;"
            : "-fx-text-fill: " + Theme.muted() + ";");
        routeList.refresh();
        if (!report.agrees())
            landRouteDiff(report, askedAs);
    }

    /** Puts the findings in a result tab, the way every other run of this window puts its verdicts. */
    private void landRouteDiff(HttpRouteDiff.Report report, String askedAs) {
        List<String[]> rows = new ArrayList<>();
        for (HttpRouteDiff.Finding finding : report.findings())
            rows.add(new String[] {
                PROBLEM_MARK + " " + switch (finding.kind()) {
                    case UNDECLARED -> "live, not declared";
                    case NOT_REGISTERED -> "declared, not registered";
                    case ABSENT_BUT_LIVE -> "declared absent, but live";
                },
                finding.name(),
                // A COUNT OF ZERO IS WRITTEN, not left blank: "the server registers this none times"
                // is the finding for a NOT_REGISTERED row, and an empty cell reads as unmeasured.
                String.valueOf(finding.liveCount()),
                String.valueOf(finding.declaredRows()),
                finding.says()});
        ResultView view = targetView(false);
        view.statement = "http-routes — the table this server's router actually holds, compared with "
            + HttpRoutes.CATALOGUE + " as it is built into this tool, asked as " + askedAs
            + "\n\nNothing was sent at any of the routes named below: the server read its own router"
            + " and answered. " + report.headline();
        view.statementIsExecutable = false;
        view.origin = ResultOrigin.NONE;
        view.originLive = false;
        view.showStatement(showStatement.isSelected());
        String tally = rows.size() + (rows.size() == 1 ? " disagreement" : " disagreements");
        // IN FRONT BEFORE THE VERDICT IS WRITTEN: describe() only reaches the bar when its view is the
        // one showing, so a tab landed behind another would set a message nobody would see until they
        // clicked -- and the bar would meanwhile be saying whatever it said last, which in the first
        // run of this was a sign-in notice sitting under a table of findings.
        results.getSelectionModel().select(view.tab);
        show(view, new Result(ROUTE_DIFF_COLUMNS, rows, tally, ROUTE_DIFF_VERDICT_COLUMN));
        settled(view, "http-routes", tally);
        // AFTER settled(), which writes its own tally to the bar. The verdict is the thing worth
        // reading, and it goes on last for the same reason the sweep's does.
        describe(view, report.headline());
    }

    /** One column of the route table, in the ink its own answer deserves. */
    private TableColumn<HttpRoutes.Route, String> routeColumn(
            String header, double width,
            java.util.function.Function<HttpRoutes.Route, String> read,
            java.util.function.Function<HttpRoutes.Route, javafx.scene.paint.Color> ink) {
        TableColumn<HttpRoutes.Route, String> column = new TableColumn<>(header);
        column.setPrefWidth(width);
        column.setMinWidth(Math.min(width, 80));
        column.setCellValueFactory(row ->
            new javafx.beans.property.SimpleStringProperty(read.apply(row.getValue())));
        column.setCellFactory(unused -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                HttpRoutes.Route route = empty ? null : (HttpRoutes.Route) getTableRow().getItem();
                setTextFill(route == null ? Theme.plain() : ink.apply(route));
            }
        });
        return column;
    }

    /**
     * Read the catalogue, and remember what went wrong if it could not be read.
     *
     * <p>A MISSING FILE IS REPORTED, NOT DRAWN AS AN EMPTY TABLE. "No routes" and "no catalogue here"
     * look identical in a table and mean opposite things -- the first would be a server with nothing
     * on it, the second is this tool running somewhere that is not a checkout.
     */
    /**
     * The bundled catalogue, or the reason there is none to draw.
     *
     * <p>No path and no working directory: it is a resource of kbs-cli-application, so the tool reads
     * its own copy and a window started from anywhere reads the same rows. What it cannot do is notice
     * an edit -- see the note where this is called.
     */
    private void readRoutes() {
        try {
            routes = HttpRoutes.catalogue();
            routesProblem = routes.isEmpty()
                            ? HttpRoutes.CATALOGUE + " is bundled with this tool but holds no rows."
                            : null;
        } catch (Exception unreadable) {
            routes = List.of();
            routesProblem = problemWords(unreadable);
        }
    }

    /**
     * Why there is nothing to draw, in words that are never empty.
     *
     * <p>A MESSAGE IS NOT GUARANTEED: {@code getMessage()} is null on plenty of exceptions, and a null
     * stored here reads as "no problem" by the time the list is drawn -- an empty table captioned
     * "0 routes declared", which is the one outcome this whole branch exists to prevent. A class name
     * is a poor sentence and a far better one than silence.
     */
    private String problemWords(Exception unreadable) {
        String said = unreadable.getMessage();
        return said == null || said.isBlank() ? unreadable.toString() : said;
    }

    private void showRouteList() {
        if (routeList == null)
            return;
        String typed = routeFilter.getText() == null ? ""
                       : routeFilter.getText().strip().toLowerCase(java.util.Locale.ROOT);
        List<HttpRoutes.Route> shown = new ArrayList<>();
        for (HttpRoutes.Route route : routes)
            if ((!routesOpenOnly.isSelected() || route.openWrite()) && matchesRouteFilter(route, typed))
                shown.add(route);
        HttpRoutes.Route was = routeList.getSelectionModel().getSelectedItem();
        routeList.getItems().setAll(shown);
        if (was != null && shown.contains(was))
            routeList.getSelectionModel().select(was);

        long open = routes.stream().filter(HttpRoutes.Route::openWrite).count();
        StringBuilder said = new StringBuilder();
        if (routesProblem != null) {
            said.append("✖ ").append(routesProblem);
        } else {
            if (!typed.isEmpty() || routesOpenOnly.isSelected()) {
                long byPath = shown.stream()
                    .filter(route -> typed.isEmpty()
                                     || route.path().toLowerCase(java.util.Locale.ROOT).contains(typed))
                    .count();
                said.append("Showing ").append(shown.size());
                if (!typed.isEmpty())
                    said.append(" — ").append(byPath).append(" by path, ")
                        .append(shown.size() - byPath).append(" elsewhere in the row");
                said.append(". ");
            }
            said.append(routes.size()).append(" routes declared; ").append(open)
                .append(" are reachable by anybody AND change stored data. Read from the copy of ")
                .append(HttpRoutes.CATALOGUE).append(" built into this tool, not from a server:")
                .append(" this is what the catalogue SAYS, which is why nothing here is proof.");
        }
        routesCount.setText(said.toString());
        // WHERE TO GO TO CHANGE IT, and the one thing a built-in copy cannot promise. Spent on a
        // tooltip rather than three lines of a status line, but spent: a reader who assumed this was
        // today's file would be wrong in exactly the case that matters, a catalogue edited this morning.
        routesCount.setTooltip(new Tooltip(
            "Bundled with this tool, so these rows are as old as this build: an edit shows here once"
            + " kbs-cli-application is rebuilt.\nEdited at " + HttpRoutes.SOURCE));
    }

    /**
     * What the filter looks at: the path, the module, and the three judgement columns.
     *
     * <p>NOT THE SUMMARY -- the same rule the endpoints filter settled on. A summary here runs to a
     * paragraph, and a row that matched on a word buried in one would be a result its reader cannot
     * account for. Everything matched is either on screen or named in the tooltip.
     */
    private static boolean matchesRouteFilter(HttpRoutes.Route route, String wanted) {
        if (wanted.isEmpty())
            return true;
        return (route.path() + " " + route.module() + " " + route.caller() + " "
                + route.binding() + " " + route.kind())
            .toLowerCase(java.util.Locale.ROOT).contains(wanted);
    }

    /** The chosen route in sentences: the columns said in words, then the catalogue's own note. */
    private void showRouteDetail(HttpRoutes.Route route) {
        if (routeDetail == null)
            return;
        routeDetail.getChildren().clear();
        if (route == null) {
            Label none = new Label("Pick a route.");
            none.setStyle("-fx-text-fill: " + Theme.muted() + ";");
            routeDetail.getChildren().add(none);
            return;
        }
        Label path = new Label(route.path());
        path.setWrapText(true);
        path.setStyle("-fx-font-weight: bold; -fx-font-family: 'monospace';");
        path.setTextFill(Theme.plain());
        routeDetail.getChildren().add(path);
        routeDetail.getChildren().add(routeLine("Answers to", route.methods().isEmpty() ? "—"
            : "any".equals(route.methods()) ? "any method: it is registered without one"
              : route.methods(), false));
        routeDetail.getChildren().add(routeLine("Registered by", route.module(), false));
        routeDetail.getChildren().add(routeLine("Caller", HttpRoutes.callerInWords(route.caller()),
                                                route.unauthenticated()));
        routeDetail.getChildren().add(routeLine("Binds", HttpRoutes.bindingInWords(route.binding()),
                                                "none".equals(route.binding())));
        routeDetail.getChildren().add(routeLine("Does", HttpRoutes.kindInWords(route.kind()),
                                                route.writes()));
        if (!route.summary().isEmpty()) {
            Label note = new Label(route.summary());
            note.setWrapText(true);
            note.maxWidthProperty().bind(routeDetail.widthProperty().subtract(24));
            note.setStyle("-fx-text-fill: " + Theme.muted() + ";");
            routeDetail.getChildren().add(note);
        }
    }

    /** One labelled line of the drill-down, loud where the answer is a finding. */
    private javafx.scene.Node routeLine(String label, String said, boolean loud) {
        javafx.scene.text.Text named = new javafx.scene.text.Text(label + ": ");
        named.setFill(Theme.mutedMark());
        javafx.scene.text.Text value = new javafx.scene.text.Text(said);
        value.setFill(loud ? Theme.badMark() : Theme.plain());
        javafx.scene.text.TextFlow line = new javafx.scene.text.TextFlow(named, value);
        line.setMaxWidth(Double.MAX_VALUE);
        return line;
    }

    private javafx.scene.Node buildEndpointsPanel() {
        Label title = new Label("The server's operations: which this tool may call, and what each must answer");
        title.setWrapText(true);
        // AND ITS OWN HEIGHT. A wrapped Label in a VBox short of room shrinks towards its minimum,
        // which is one ellipsised line -- the trap the sweep panel's progress bar documents, in its
        // other form. The note below already carried this line; the title did not, and showed "…".
        title.setMinHeight(Region.USE_PREF_SIZE);
        title.setStyle("-fx-font-weight: bold;");

        // THE SAME WORDS, BEHIND A TAB. Six wrapped lines of prose above a list of 122 rows left four
        // rows on screen, and a catalogue you can see four rows of is one nobody searches -- which is
        // what this panel is for. They are one click into the drill-down now, which is where something
        // you read once and then know belongs. Nothing in them was shortened to make them fit.
        endpointsNote = new Label("Bus endpoints run AS THE SERVER behind their own guards, which is why"
            + " no"
            + " probe sees them: the probes ask what a client statement may read, and an endpoint is not"
            + " a statement.\n\nFour of them are an allow-list this tool may send — on purpose, because a"
            + " bus address is an operation and the next one along may write. The rest are shown so the"
            + " surface can be seen, and Call does not reach them.\n\nA check asserts either the server's"
            + " exact refusal sentence or a reply of the declared SHAPE: the keys it may carry and nothing"
            + " else, which is how \"no amounts\", \"no persons\" and \"no e-mail\" are held.");
        endpointsNote.setWrapText(true);
        endpointsNote.setMinHeight(Region.USE_PREF_SIZE);
        endpointsNote.setPadding(new Insets(8));

        // THE BOX THE DOMAIN BROWSER HAS, over the same kind of list and for the same reason: the
        // question somebody opens this panel with is a WORD -- "payment", "push", "monitor" -- and not
        // a position in the catalogue's order, which is the order the file happens to be written in.
        endpointFilter = new TextField();
        endpointFilter.setPromptText("filter operations…");
        endpointFilter.setTooltip(new Tooltip("Matches the operation's name and its bus address — so a"
            + " service name finds everything under it. Not the summary: hover a row to read that."));
        endpointFilter.textProperty().addListener((o, was, is) -> showEndpointList());
        HBox.setHgrow(endpointFilter, Priority.ALWAYS);

        endpointList = new TableView<>();
        endpointList.setMinHeight(60);
        endpointList.setMinWidth(0);
        // NOT "No endpoints". The list is filtered now, so empty has two meanings and only one of them
        // is about the catalogue: a reader who has just typed a word is owed the one that is about them.
        endpointList.setPlaceholder(new Label("No operation matches."));

        // THE PLAY MARK IS THE ALLOW-LIST, DRAWN. It is the Run button's own triangle, the one glyph in
        // this window that already means "this tool sends it", and the rows carrying it are exactly the
        // four Call can reach. The name beside it is coloured too, so the distinction does not rest on
        // a 9px shape alone -- the rule the class list's padlock note states.
        TableColumn<Endpoints.Declared, Endpoints.Declared> sends = new TableColumn<>("");
        sends.setCellValueFactory(f -> new SimpleObjectProperty<>(f.getValue()));
        sends.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Endpoints.Declared row, boolean empty) {
                super.updateItem(row, empty);
                setText(null);
                boolean sendable = !empty && row != null && row.callable();
                setGraphic(sendable ? Icons.play(9) : null);
                setTooltip(!sendable ? null : new Tooltip("Call reaches this one: it is in the allow-list"
                    + " this tool may send."));
            }
        });
        // FIXED at all three of min, pref and max: a constrained resize policy divides the slack among
        // the columns that will take it, and a mark column that grows is 60px of empty space beside a
        // name column that needed them.
        sends.setMinWidth(20);
        sends.setPrefWidth(20);
        sends.setMaxWidth(20);
        sends.setSortable(false);
        sends.setResizable(false);

        TableColumn<Endpoints.Declared, String> operation = new TableColumn<>("Operation");
        operation.setCellValueFactory(f -> new SimpleStringProperty(endpointName(f.getValue())));
        operation.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                paint();
            }

            // Selection does not go through updateItem and it is one of the two things that decide the
            // colour below, so the cell has to hear about it separately -- the arrangement the field
            // table's name column uses two inches away.
            @Override
            public void updateSelected(boolean selected) {
                super.updateSelected(selected);
                paint();
            }

            private void paint() {
                Endpoints.Declared row = getTableRow() == null ? null : getTableRow().getItem();
                // A SELECTED ROW KEEPS ITS OWN INK, for the reason the field table gives: these colours
                // are picked against the list's background and read as a shape on the selection bar.
                // Clearing the style leaves exactly what the row showed before any of this.
                if (isEmpty() || row == null || isSelected()) {
                    setStyle("");
                    return;
                }
                // THE NAME IS OURS, AND ONLY THE FOUR HAVE ONE. A catalogue row is an operation this
                // tool does not send, so it is drawn by its address's last word and in the quiet ink.
                // Theme is read at render time rather than captured, so a flip repaints it.
                setStyle(row.callable()
                         ? "-fx-font-weight: bold; -fx-text-fill: " + Theme.css(Theme.syntax().entity()) + ";"
                         : "-fx-text-fill: " + Theme.muted() + ";");
            }
        });
        operation.setMinWidth(80);
        operation.setPrefWidth(190);

        TableColumn<Endpoints.Declared, String> forWhom = new TableColumn<>("For");
        forWhom.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().audience()));
        forWhom.setMinWidth(40);
        forWhom.setPrefWidth(58);

        // THE MEASURED HALF OF THE COLUMN BEFORE IT. "For" is what the catalogue DECLARES an address is
        // for; this is what the entry listener says it would do about THIS caller, which is a different
        // claim and belongs beside it rather than instead of it. Blank until the door has been asked,
        // and emptied the moment the picker moves -- a verdict under another caller's name is the one
        // thing this column could say that would be worse than saying nothing.
        TableColumn<Endpoints.Declared, Endpoints.Declared> atTheDoor = new TableColumn<>("At the door");
        atTheDoor.setCellValueFactory(f -> new SimpleObjectProperty<>(f.getValue()));
        atTheDoor.setMinWidth(40);
        atTheDoor.setPrefWidth(150);
        atTheDoor.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Endpoints.Declared declared, boolean empty) {
                super.updateItem(declared, empty);
                EntryGuardReport.Row row = empty || declared == null
                    ? null : doorByAddress.get(declared.address());
                setText(row == null ? null : row.outcome());
                setTooltip(row == null ? null : new Tooltip(
                    (row.belowAudience()
                         ? "The entry listener places this caller below the declared audience."
                         : "The entry listener does not refuse this caller at the door.")
                    + (row.refusedNow() ? " It is refusing it now."
                                        : " It is NOT refusing it now — the stage is observing.")
                    + "\nThis is the door only. The endpoint still applies its own checks to a call's"
                    + " argument, and this question sent none."));
                paint();
            }

            // REPAINTED ON SELECTION, as the "write" cell two columns along does: a selected row draws
            // its own background, and an ink picked against the table's own loses contrast on it.
            @Override
            public void updateSelected(boolean selected) {
                super.updateSelected(selected);
                paint();
            }

            private void paint() {
                Endpoints.Declared declared = getItem();
                EntryGuardReport.Row row = isEmpty() || isSelected() || declared == null
                    ? null : doorByAddress.get(declared.address());
                // RED ONLY WHERE THE DOOR IS ACTUALLY SHUT. Theme.shutMark is documented as "a root the
                // server REFUSED that caller", and while the stage is observing it refuses nobody -- all
                // 133 rows come back refusedNow=false. Painting the 101 below-audience rows red would
                // state a refusal that is not happening, on the one screen built to tell what is
                // declared apart from what is done. Those take the information blue instead, which
                // Theme.unjudged is for: a fact worth knowing that is not a verdict. The day ENFORCING
                // goes true, the rows that start being refused turn red here on their own.
                //
                // NO GREEN ON THE ADMITTED ROWS, deliberately, and this is the one that matters.
                // Theme.openMark means "a root the caller COULD read". The door is a floor, not a
                // permission: submitDocumentChanges sits at public here and WRITES, and the endpoint's
                // own checks still run on an argument this question never sent. Green would read as
                // "safe for this caller", the single thing this column must never say -- so admitted
                // rows keep the table's own ink and make their point in words.
                String ink = row == null ? null
                    : row.refusedNow() ? Theme.css(Theme.shutMark())
                    : row.belowAudience() ? Theme.css(Theme.unjudged())
                    : null;
                setStyle(ink == null ? "" : "-fx-text-fill: " + ink + ";");
            }
        });

        TableColumn<Endpoints.Declared, String> doesWhat = new TableColumn<>("Does");
        doesWhat.setCellValueFactory(f -> new SimpleStringProperty(f.getValue().kind()));
        doesWhat.setMinWidth(40);
        doesWhat.setPrefWidth(58);
        // "write" IN THE WARNING INK, on a catalogue that is mostly writes. What the reader scanning
        // this column is looking for is the operations that change something, and sixty identical
        // greys is the shape that hides them. The QUESTION MARK is deliberately not painted: "nobody
        // has worked it out" is a fact about the declaration, not a verdict about the operation, and
        // colouring it would turn one into the other.
        doesWhat.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                paint();
            }

            @Override
            public void updateSelected(boolean selected) {
                super.updateSelected(selected);
                paint();
            }

            private void paint() {
                setStyle(isEmpty() || isSelected() || !"write".equals(getItem())
                         ? "" : "-fx-text-fill: " + Theme.css(Theme.badMark()) + ";");
            }
        });

        // IN ONE GO, for the reason the field table's note gives: a constrained policy runs on every
        // change to the column list, so adding them one at a time stretches the first to fill the pane
        // and starves the rest.
        endpointList.getColumns().addAll(java.util.List.of(sends, operation, forWhom, atTheDoor, doesWhat));
        endpointList.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        // THE ADDRESS AND THE SUMMARY, ON THE ROW. The list this table replaced printed both under
        // every name and the table has room for neither, which is the one thing the table lost. The
        // address is also the half of the filter that is not drawn, so this is where a row matched on
        // its service -- "securitywatch", "payment" -- shows what it matched.
        endpointList.setRowFactory(view -> new javafx.scene.control.TableRow<>() {
            @Override
            protected void updateItem(Endpoints.Declared row, boolean empty) {
                super.updateItem(row, empty);
                setTooltip(empty || row == null ? null
                           : new Tooltip(row.address() + "\n\n" + row.summary()));
            }
        });

        endpointsCaller = new Label();
        endpointsCaller.setWrapText(true);
        endpointsCaller.setMinHeight(Region.USE_PREF_SIZE);

        endpointsAll.setText("All operations");
        endpointsAll.setOnAction(event -> showEndpointList());
        endpointsAll.setTooltip(new Tooltip("The declared catalogue — every bus operation, not only the"
            + " four this tool may send. Call stays fenced to those four."));
        endpointsCount = new Label();
        endpointsCount.setWrapText(true);
        endpointsCount.setMinHeight(Region.USE_PREF_SIZE);

        // THE DRILL-DOWN: what the selected row IS, what a run of the checks found, and why the panel
        // exists at all. The first of the three is the one that was missing -- a row is four short
        // words, and everything an operator needs before deciding whether an address matters to them
        // was reachable only by pressing Call on it.
        endpointDetailPlaceholder = new Label("Pick an operation.");
        endpointDetail = new VBox(6);
        // BY HAND, not through scrollable(). This tab's content is a box of labels, and the class the
        // wrapper adds styles the node it is put on and nothing below it. Named here so the descendant
        // rule reaches only the two boxes that hold prose -- the panels scrollable() also wraps hold
        // tables, where an ink is a fact about the row and not decoration.
        endpointDetail.getStyleClass().add("readable-prose-tree");
        endpointDetail.setPadding(new Insets(8));
        endpointDetail.setMinWidth(0);

        endpointsRun.setOnAction(event -> runEndpointChecks());
        endpointsAsk.setOnAction(event -> askTheDoor());
        endpointsAsk.setTooltip(new Tooltip("What the entry listener would decide for this caller on"
            + " every declared address. It calls none of them, so it may ask about the ones that"
            + " write — which the allow-list beside it cannot."));
        endpointsCall.setOnAction(event -> callEndpoint(endpointList.getSelectionModel().getSelectedItem()));
        endpointsCall.setTooltip(new Tooltip("Call the selected endpoint with values you give, as the"
            + " caller in the header, and show what comes back."));
        // NOTHING SELECTED, NOTHING TO CALL. The button says which endpoint it would call by being
        // reachable only from a chosen row: there is no name box, because the list IS the allow-list.
        // AND NOTHING OUTSIDE THE FOUR, whatever the list is showing. The catalogue names 122
        // operations, most of which write; drawing them is how an operator sees the surface, and being
        // able to press Call on one would be precisely what the allow-list exists to prevent. The fence
        // is this binding and the null check in callEndpoint, not the contents of the list -- and the
        // filter above changes what is in the list on every keystroke, which is one more reason the
        // fence cannot live there.
        endpointsCall.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(
            () -> {
                Endpoints.Declared chosen = endpointList.getSelectionModel().getSelectedItem();
                return chosen == null || !chosen.callable();
            },
            endpointList.getSelectionModel().selectedItemProperty()));
        endpointList.getSelectionModel().selectedItemProperty().addListener(
            (o, was, is) -> showEndpointDetail(is));
        endpointList.setOnMouseClicked(clicked -> {
            if (clicked.getClickCount() == 2)
                callEndpoint(endpointList.getSelectionModel().getSelectedItem());
        });
        endpointsRun.setTooltip(new Tooltip("Call each endpoint as the caller in the header, and judge"
            + " the answer against what the check declares for that kind of caller."));
        endpointsProgress = new Label();
        endpointsProgress.setWrapText(true);
        endpointsProgress.setMinHeight(Region.USE_PREF_SIZE);

        endpointChecks = new ListView<>();
        endpointChecks.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(String[] row, boolean empty) {
                super.updateItem(row, empty);
                if (empty || row == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                javafx.scene.text.Text mark = new javafx.scene.text.Text(row[0] + " ");
                mark.setFill("✓".equals(row[0]) ? Theme.goodMark()
                             : "✗".equals(row[0]) ? Theme.badMark() : Theme.mutedMark());
                mark.setStyle("-fx-font-weight: bold;");
                javafx.scene.text.Text named = new javafx.scene.text.Text(row[1]);
                named.setFill(Theme.plain());
                named.setStyle("-fx-font-weight: bold;");
                javafx.scene.text.TextFlow top = new javafx.scene.text.TextFlow(mark, named);
                Label said = new Label(row[2]);
                said.setWrapText(true);
                said.maxWidthProperty().bind(endpointChecks.widthProperty().subtract(34));
                said.setStyle("-fx-text-fill: " + Theme.muted() + ";");
                VBox lines = new VBox(2, top, said);
                lines.setPadding(new Insets(3, 0, 3, 0));
                setText(null);
                setGraphic(lines);
            }
        });
        endpointChecks.setPlaceholder(new Label("Nothing run yet."));
        endpointChecks.setMinHeight(0);

        javafx.scene.control.Tab detailTab =
            new javafx.scene.control.Tab("Endpoint", scrollable(endpointDetail));
        javafx.scene.control.Tab checksTab = new javafx.scene.control.Tab("Checks", endpointChecks);
        endpointsDoor = new Label("Nothing asked yet. \u2018Ask the door\u2019 answers, for this caller,"
            + " what the bus entry listener would decide on every declared address \u2014 without calling"
            + " any of them, which is why it may ask about the ones that write.");
        endpointsDoor.setWrapText(true);
        endpointsDoor.setMinHeight(Region.USE_PREF_SIZE);
        endpointsDoor.setPadding(new Insets(8));
        // MONOSPACED, because the summary is a table of counts and a proportional font turns its
        // columns into a paragraph. The placeholder above wraps; once an answer lands the lines are
        // preformatted and wrapping them would do the same damage.
        // SEMI-BOLD THROUGH THE FAMILY, which is the only way to reach it here. The first attempt was
        // "-fx-font-weight: 600", which does nothing: JavaFX has no weight between regular and BOLD,
        // as DqlSyntaxDecorator found when the editor's comments were asked for the same thing. The
        // third weight exists only because JetBrains Mono SemiBold is bundled and JavaFX files it
        // under its own family name. Fonts.semiBold() is null when that bundle did not load, and then
        // this falls to the regular mono rather than faking a weight the window cannot draw.
        String summaryFamily = Fonts.semiBold() != null ? Fonts.semiBold() : Fonts.mono();
        endpointsDoor.setStyle("-fx-font-family: '" + summaryFamily + "';");
        javafx.scene.control.Tab doorTab =
            new javafx.scene.control.Tab("Door", scrollable(endpointsDoor));
        javafx.scene.control.Tab aboutTab =
            new javafx.scene.control.Tab("About", scrollable(endpointsNote));
        // THE RAIL'S OWN GLYPHS, at a tab label's own height: one mark, one meaning, wherever it is
        // drawn -- the rule the domain browser's drill-down states. All three follow the theme, which
        // the two-argument Icons calls do not: an icon given a colour keeps the colour it was given,
        // and a tab graphic in the light theme's ink on a dark tab strip is the bug this window has
        // written down twice already.
        detailTab.setGraphic(Icons.list(13));
        checksTab.setGraphic(Icons.flask(13));
        // THE MARK OF SOMEBODY COMING IN, which is what the entry listener judges. Two glyphs were
        // wrong before this one: the padlock reads better but lockClosed takes a colour, and an icon
        // given a colour keeps it when the theme flips — the tab-strip bug written down twice here
        // already, so a tab graphic must be one of the one-argument calls. The server mark was free
        // of that fault and already means this whole panel, on the rail at 18px; one mark, one
        // meaning, so it could not also mean a tab inside it.
        doorTab.setGraphic(Icons.signIn(13));
        aboutTab.setGraphic(Icons.help(13));
        javafx.scene.control.TabPane drill =
            new javafx.scene.control.TabPane(detailTab, checksTab, doorTab, aboutTab);
        // UNCLOSABLE, all three: they are views of one selection, not documents. A tab closed by
        // accident has no way back short of restarting the window.
        drill.setTabClosingPolicy(javafx.scene.control.TabPane.TabClosingPolicy.UNAVAILABLE);
        drill.setMinHeight(60);
        drill.setMinWidth(0);

        endpointsSplit = new SplitPane(endpointList, drill);
        endpointsSplit.setOrientation(javafx.geometry.Orientation.VERTICAL);
        // A LITTLE OVER HALF TO THE TABLE: it is what somebody came here to search, and the drill-down
        // is what they read once they have found a row -- and it scrolls, while a table of 122 that
        // shows six rows does not really answer anything.
        endpointsSplit.setDividerPositions(0.55);

        HBox filterRow = new HBox(6, endpointFilter, endpointsAll);
        filterRow.setAlignment(Pos.CENTER_LEFT);
        VBox body = new VBox(8, title, filterRow, endpointsSplit, endpointsCount, endpointsCaller,
                             new HBox(6, endpointsRun, endpointsCall, endpointsAsk), endpointsProgress);
        body.setPadding(new Insets(10));
        // Without this the box is as wide as its widest child wants to be and the divider clips it --
        // the trap the domain browser's note describes, undone by the same one line.
        body.setMinWidth(0);
        VBox.setVgrow(endpointsSplit, Priority.ALWAYS);
        showEndpointList();
        showEndpointDetail(null);
        showEndpointCaller();
        return body;
    }

    /**
     * What to call one row: our own name for the four, and the address's last word for the rest.
     *
     * <p>The distinction is not cosmetic. A name is something this tool gave an operation it may send;
     * a catalogue row has none, and inventing one would suggest the tool knows more about it than the
     * single line the declaration carries.
     */
    private static String endpointName(Endpoints.Declared row) {
        Endpoints.Endpoint endpoint = row.endpoint();
        return endpoint != null ? endpoint.name()
               : row.address().substring(row.address().lastIndexOf('/') + 1);
    }

    /**
     * The catalogue's audience code, in words.
     *
     * <p>The three that name an ARM are read from {@link VisibilityDeclaration.Arm} rather than spelled
     * again here, so this panel and the declaration cannot come to two opinions about what {@code fo}
     * means. The other two are the catalogue's own vocabulary and have no arm to read.
     */
    private static String audienceInWords(String code) {
        VisibilityDeclaration.Arm arm = VisibilityDeclaration.Arm.ofCode(code);
        if (arm != null)
            return arm.label();
        return switch (code == null ? "" : code.strip()) {
            case "public" -> "anyone, with no session at all";
            case "server" -> "the server itself, never a client";
            default -> "nobody yet — it is not classified";
        };
    }

    /** Whether a successful call changes stored data, said rather than abbreviated. */
    private static String kindInWords(String kind) {
        return switch (kind == null ? "" : kind.strip()) {
            case "read" -> "reads: a successful call changes nothing stored";
            case "write" -> "WRITES: a successful call changes stored data";
            default -> "nobody has worked out whether it writes";
        };
    }

    /**
     * Everything the declaration knows about one operation, under the table that found it.
     *
     * <h3>Why it is worth a pane</h3>
     *
     * <p>A row is four short words: a name, a tier code, "read" or "write". What somebody actually
     * needs before deciding whether an address matters to them is the rest of it — the full bus
     * address, what the tier code means in English, the line the catalogue carries, the values the
     * endpoint has to be given, and what a check says it must answer to each kind of caller. All of
     * that existed already; until now the only way to see any of it was to press Call, which is the
     * one thing a reader looking at an unfamiliar operation should not have to do first.
     *
     * <h3>It states the fence rather than implying it</h3>
     *
     * <p>A row drawn here is not thereby reachable: 118 of the 122 are shown so the surface can be
     * seen, and Call cannot send them. The pane says which of the two it is looking at in words,
     * instead of leaving a greyed-out button to suggest it.
     */
    private void showEndpointDetail(Endpoints.Declared row) {
        if (endpointDetail == null)
            return;
        endpointDetail.getChildren().clear();
        if (row == null) {
            // RE-STATED on every call, not styled once at build: this label outlives a theme flip, and
            // a style string baked in during a light startup keeps #555555 on #3c3f41 afterwards --
            // 1.42:1, which is the measurement restyleMutedLabels exists for.
            endpointDetailPlaceholder.setStyle("-fx-text-fill: " + Theme.muted() + ";");
            endpointDetail.getChildren().add(endpointDetailPlaceholder);
            return;
        }
        Endpoints.Endpoint endpoint = row.endpoint();
        Label name = new Label(endpointName(row));
        name.setWrapText(true);
        name.setMinHeight(Region.USE_PREF_SIZE);
        name.setStyle("-fx-font-weight: bold; -fx-text-fill: "
                      + (endpoint != null ? Theme.css(Theme.syntax().entity()) : Theme.css(Theme.plain()))
                      + ";");
        endpointDetail.getChildren().addAll(name, detailLine(row.address()));
        // WHO IT IS FOR, IN WORDS. The column has room for `bo` and nothing else, and `bo` is the
        // catalogue's vocabulary rather than English: it means nothing to a reader who has not read
        // that file's header, which is most readers of this window.
        endpointDetail.getChildren().add(detailLine(row.classified()
            ? "Meant for " + audienceInWords(row.audience()) + ". It " + kindInWords(row.kind()) + "."
            : "Nobody has classified this one yet — neither who it is for, nor whether it writes. The"
              + " catalogue says so rather than guessing, and a check fails if that number goes up."));
        Label says = new Label(endpoint != null ? endpoint.summary() : row.summary());
        says.setWrapText(true);
        says.setMinHeight(Region.USE_PREF_SIZE);
        endpointDetail.getChildren().add(says);

        if (endpoint == null) {
            endpointDetail.getChildren().add(detailLine("Call does not reach this one. It is drawn so the"
                + " surface can be seen; the four this tool may send carry the ▶ mark in the list."));
            return;
        }
        Label sends = new Label("Call sends this one.");
        sends.setWrapText(true);
        sends.setMinHeight(Region.USE_PREF_SIZE);
        sends.setStyle("-fx-font-weight: bold;");
        endpointDetail.getChildren().add(sends);
        for (Endpoints.Argument argument : Endpoints.argumentsOf(endpoint))
            // THE CREDENTIAL IS NAMED AS ONE. The cart uuid is not a parameter — it is the whole of a
            // guest's claim to those bookings — and a pane listing it beside "Event id" as though the
            // two were the same kind of thing would teach the wrong lesson about it.
            endpointDetail.getChildren().add(detailLine("·  " + argument.label() + " — " + argument.hint()
                + (argument.secret() ? "  (a credential: never echoed, never saved)" : "")));

        List<Endpoints.EndpointCheck> about = new ArrayList<>();
        for (Endpoints.EndpointCheck check : Endpoints.checks())
            if (check.endpoint() == endpoint)
                about.add(check);
        if (about.isEmpty())
            return;
        Label asks = new Label(about.size() == 1 ? "One check asks it:"
                                                 : about.size() + " checks ask it:");
        asks.setWrapText(true);
        asks.setMinHeight(Region.USE_PREF_SIZE);
        asks.setStyle("-fx-font-weight: bold;");
        endpointDetail.getChildren().add(asks);
        for (Endpoints.EndpointCheck check : about) {
            Label named = new Label(check.name());
            named.setWrapText(true);
            named.setMinHeight(Region.USE_PREF_SIZE);
            endpointDetail.getChildren().addAll(named, detailLine(check.summary()));
            // EVERY KIND, INCLUDING THE ONES IT SAYS NOTHING ABOUT. A check that declares nothing for a
            // caller is not run as that caller at all, and a pane that silently left the line out would
            // leave a reader to conclude the opposite — that it had been asked and had passed.
            for (Endpoints.CallerKind kind : Endpoints.CallerKind.values()) {
                Endpoints.Expect expect = check.expectationFor(kind);
                endpointDetail.getChildren().add(detailLine("     " + kind.label() + " → "
                    + (expect == null ? "nothing declared, so it is not asked as this caller"
                                      : expect.description())));
            }
        }
    }

    /**
     * One wrapped line of the drill-down, which is most of what the drill-down is made of.
     *
     * <h3>It stopped being quiet on 2026-12-15</h3>
     *
     * <p>These lines were {@link Theme#muted()}, and that is the right ink for a note under a control:
     * the eye is on the control and the note is there if wanted. It is the wrong ink for this, because
     * here there is no control -- an endpoint's address, what it is meant for, what Call sends and what
     * every check asserts about it ARE the tab, and a reader who opened it is reading nothing else. The
     * quiet ink measures 4.63:1 on the panel in the dark theme: over the line for AA and still hard
     * going for a page of small dense text, which is what the window reported twice.
     *
     * <p>The structure survives without it. The headings are bold, the name carries the entity colour,
     * and the per-caller lines are indented; none of that was ever the colour's work.
     *
     * <h3>And no style string at all</h3>
     *
     * <p>The ink comes from the {@code readable-prose-tree} rule on the box, not from a fill written
     * here. A baked string is what left this panel's explanation at the light theme's #555555 on a dark
     * #3c3f41 -- 1.42:1 -- until something rebuilt it, and the rebuild is only as reliable as somebody
     * remembering to ask for one. A sheet is re-resolved on the flip itself.
     */
    private static Label detailLine(String words) {
        Label line = new Label(words);
        line.setWrapText(true);
        line.setMinHeight(Region.USE_PREF_SIZE);
        return line;
    }

    /**
     * Which kind of caller the endpoints' guards will see this window as.
     *
     * <p>The same three-way the terminal makes, and deliberately the same order: a window with no
     * session is nobody, the cart-link slot is a guest, and anything else holds an account. Asked afresh
     * every time rather than kept, because the picker in the header moves.
     */
    private Endpoints.CallerKind callerKind() throws java.io.IOException {
        if (anonymousCaller)
            return Endpoints.CallerKind.ANONYMOUS;
        return VisibilityDeclaration.Arm.GUEST_USERNAME.equals(callerEntry().username())
             ? Endpoints.CallerKind.GUEST : Endpoints.CallerKind.MEMBER;
    }

    /**
     * Calls one endpoint with values the operator gives, and shows what the server answers.
     *
     * <h3>Why a dialog that stays open</h3>
     *
     * <p>Because the question is never asked once. "What does this caller get for scope=video" is
     * followed by audio, and by the same call as somebody else — and a dialog that shut on every answer
     * would make the operator retype the argument to ask the obvious next question. Call leaves it up,
     * with the last reply underneath.
     *
     * <h3>The cart uuid is not a parameter</h3>
     *
     * <p>It is the whole of a guest's claim to those bookings: whoever holds it reads them. The command
     * line asks for it at a prompt rather than as a word, to keep it out of shell history; this asks for
     * it in a password field and clears it when the dialog closes. It is not saved with the call, does
     * not reach the history file or a favourite, and is never echoed into the reply pane.
     *
     * <p>Nor is the REPLY saved. cartPendingBookings answers with bookings, claimableBookings with a
     * person's documents: real answers about real people, which is the point of asking. They stay on
     * screen for as long as the dialog is open and go no further.
     */
    private void callEndpoint(Endpoints.Declared chosen) {
        Endpoints.Endpoint endpoint = sendable(chosen);
        if (endpoint == null)
            return;
        Endpoints.CallerKind kind;
        try {
            kind = callerKind();
        } catch (RuntimeException | java.io.IOException noCaller) {
            // NO CALLER, NO CALL. callerEntry throws when the chosen slot holds no usable session, and
            // reading it is an IO operation; either way the answer is the same and it is said where the
            // run would have been reported, not in a second dialog on top of the one being opened.
            endpointsProgress.setText("✖ " + noCaller.getMessage());
            return;
        }
        callDialog(endpoint, kind).showAndWait();
    }

    /**
     * The dialog {@link #callEndpoint} shows: built apart from the showing, so what it asks for can be
     * read by a check without a modal window nobody is there to close.
     */
    private Alert callDialog(Endpoints.Endpoint endpoint, Endpoints.CallerKind kind) {
        Alert ask = themedAlert(Alert.AlertType.INFORMATION);
        ask.initOwner(stage);
        ask.setTitle("Call " + endpoint.name());
        ask.setHeaderText(endpoint.name() + " — " + callingAs(kind).toLowerCase(java.util.Locale.ROOT));
        Label address = new Label(endpoint.address());
        address.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        // THE SECOND COLUMN TAKES THE SLACK. Without it the fields keep their preferred width and run
        // off the side of a dialog sized to its labels: an endpoint URL is longer than any column count.
        javafx.scene.layout.ColumnConstraints labels = new javafx.scene.layout.ColumnConstraints();
        javafx.scene.layout.ColumnConstraints fields = new javafx.scene.layout.ColumnConstraints();
        fields.setHgrow(Priority.ALWAYS);
        fields.setFillWidth(true);
        grid.getColumnConstraints().setAll(labels, fields);
        java.util.List<Endpoints.Argument> wanted = Endpoints.argumentsOf(endpoint);
        java.util.List<java.util.function.Supplier<String>> reads = new ArrayList<>();
        java.util.List<javafx.scene.control.TextInputControl> typed = new ArrayList<>();
        int row = 0;
        for (Endpoints.Argument argument : wanted) {
            Label name = new Label(argument.label());
            javafx.scene.Node control;
            switch (argument.kind()) {
                case SECRET -> {
                    javafx.scene.control.PasswordField secret = new javafx.scene.control.PasswordField();
                    secret.setMaxWidth(Double.MAX_VALUE);
                    typed.add(secret);
                    reads.add(secret::getText);
                    control = secret;
                }
                case FLAG -> {
                    javafx.scene.control.CheckBox flag = new javafx.scene.control.CheckBox();
                    reads.add(() -> String.valueOf(flag.isSelected()));
                    control = flag;
                }
                default -> {
                    TextField text = new TextField();
                    text.setMaxWidth(Double.MAX_VALUE);
                    typed.add(text);
                    reads.add(text::getText);
                    control = text;
                }
            }
            Label hint = new Label(argument.hint());
            hint.setStyle("-fx-text-fill: " + Theme.muted() + "; -fx-font-size: 11px;");
            grid.add(name, 0, row);
            grid.add(control, 1, row);
            grid.add(hint, 1, row + 1);
            row += 2;
        }
        javafx.scene.control.TextArea answered = new javafx.scene.control.TextArea();
        answered.setEditable(false);
        answered.setWrapText(true);
        answered.setPrefRowCount(10);
        answered.setPromptText("The reply appears here. It is not saved anywhere.");
        // AND THE PROMPT IN THE THEME'S QUIET INK. Modena's own prompt colour is derived from the
        // control's background for a LIGHT control; on this one it comes out barely above the panel.
        answered.setStyle("-fx-font-family: monospace; -fx-font-size: 12px;"
                          + "-fx-prompt-text-fill: " + Theme.muted() + ";");
        Label state = new Label();
        VBox body = new VBox(8, address, grid, state, answered);
        body.setPadding(new Insets(4, 6, 0, 0));
        ask.getDialogPane().setContent(body);
        ask.getDialogPane().setPrefWidth(520);
        ask.setResizable(true);
        ButtonType call = new ButtonType("Call", javafx.scene.control.ButtonBar.ButtonData.APPLY);
        ask.getButtonTypes().setAll(call, ButtonType.CLOSE);
        Button caller = (Button) ask.getDialogPane().lookupButton(call);
        caller.setDefaultButton(true);
        // THE DIALOG STAYS. A DialogPane button closes the dialog unless the action is consumed, and
        // this one is here to be pressed again with the next value.
        caller.addEventFilter(javafx.event.ActionEvent.ACTION, pressed -> {
            pressed.consume();
            java.util.List<String> values = new ArrayList<>();
            for (java.util.function.Supplier<String> each : reads)
                values.add(each.get() == null ? "" : each.get());
            caller.setDisable(true);
            state.setText("Calling…");
            state.setStyle("-fx-text-fill: " + Theme.muted() + ";");
            long timeout = timeoutMillis;
            Thread worker = new Thread(() -> {
                String mark, said;
                try {
                    Object argument = Endpoints.argumentFor(endpoint, values);
                    BusCallRunner.Outcome outcome =
                        asCaller(() -> new BusCallRunner(timeout).call(endpoint.address(), argument));
                    mark = outcome.refused() ? "refused" : "answered";
                    said = outcome.refused() ? outcome.refusal() : Endpoints.render(outcome.reply());
                } catch (Exception failed) {
                    mark = "failed";
                    said = String.valueOf(failed.getMessage());
                }
                String markSaid = mark, text = said;
                Platform.runLater(() -> {
                    state.setText(markSaid.equals("answered") ? "answered" : markSaid);
                    state.setStyle("-fx-text-fill: " + Theme.css(markSaid.equals("answered")
                        ? Theme.goodMark() : Theme.badMark()) + ";");
                    answered.setText(text);
                    caller.setDisable(false);
                });
            }, "endpoint-call");
            worker.setDaemon(true);
            worker.start();
        });
        // THE CREDENTIAL DOES NOT OUTLIVE THE DIALOG, and neither does the answer. Nothing here is
        // written to the history store or a favourite; clearing the fields is what is left to do, and
        // it hangs off the dialog rather than off the line after showAndWait, so it still happens when
        // the window is closed by the escape key or by the title bar.
        ask.setOnHidden(gone -> {
            for (javafx.scene.control.TextInputControl field : typed)
                field.clear();
            answered.clear();
        });
        return ask;
    }

    /**
     * The endpoint a chosen row would send, or null when this tool may not send it.
     *
     * <p>THE SECOND HALF OF THE FENCE, and a method of its own so it can be asserted without opening
     * anything. The button is disabled for a row outside the allow-list, but a double-click arrives at
     * {@link #callEndpoint} whatever is under it, so the question is asked again here -- where it cannot
     * be got round by a gesture nobody thought about. A check that had to invoke the whole of
     * callEndpoint to test this would enter the dialog's nested event loop and hang rather than fail,
     * which is how the first version of it behaved under mutation.
     *
     * <p><b>The two conditions are not two fences.</b> {@code callable()} is set from
     * {@code Endpoints.ENDPOINTS} when the row is built and {@code endpoint()} searches that same list,
     * so they cannot disagree, and dropping either leaves the behaviour unchanged -- a mutation proved
     * exactly that. What protects this is that ENDPOINTS is a literal list of four, not that it is
     * consulted twice. The second condition is here to say so at the point of use, not to catch a case
     * the first would miss.
     */
    private static Endpoints.Endpoint sendable(Endpoints.Declared chosen) {
        return chosen == null || !chosen.callable() ? null : chosen.endpoint();
    }

    /**
     * Fills the table with the four this tool may call, or with everything the catalogue declares,
     * narrowed by whatever is in the filter box.
     *
     * <p>Both are {@code Declared} rows, so the columns and the Call fence do not change with the
     * toggle -- what changes is how many rows there are. The count line beneath says which of the two
     * is on screen, how much of it the filter is hiding, and how much of the catalogue nobody has
     * classified, because a reader looking at 122 rows of addresses is owed the fact that three of
     * them carry no judgement yet.
     */
    private void showEndpointList() {
        java.util.List<Endpoints.Declared> rows = Endpoints.catalogue();
        boolean all = endpointsAll.isSelected();
        String typed = endpointFilter == null || endpointFilter.getText() == null ? ""
                       : endpointFilter.getText().strip().toLowerCase(java.util.Locale.ROOT);
        java.util.List<Endpoints.Declared> shown = new ArrayList<>();
        for (Endpoints.Declared row : rows)
            if ((all || row.callable()) && matchesEndpointFilter(row, typed))
                shown.add(row);
        // ONLY WHEN THE MEMBERSHIP ACTUALLY CHANGED, and keeping the selection when it does. This runs
        // on every keystroke now: setAll drops the selected item, the selection is what fills the
        // drill-down, and a pane that emptied itself as somebody typed the next letter of the name
        // they were already reading would be the filter undoing the thing it is for.
        if (!endpointList.getItems().equals(shown)) {
            Endpoints.Declared selected = endpointList.getSelectionModel().getSelectedItem();
            endpointList.getItems().setAll(shown);
            if (selected != null && shown.contains(selected))
                endpointList.getSelectionModel().select(selected);
        }
        if (endpointsCount != null) {
            long unclassified = rows.stream().filter(row -> !row.classified()).count();
            // DECLARED, not registered. Nothing here asked a server what it runs: the catalogue is a
            // file, and the word is the difference between "the server has these" and "these are
            // written down". A running server's own list is BusCallModuleBooter's, and no endpoint
            // serves it yet.
            // THE PREFIX IS ABOUT THE FILTER, not about the tick. Unticked the panel is showing the
            // four on purpose and the sentence after this already says so; "Showing 4." in front of
            // it would make the ordinary state of the panel look like a search somebody left behind.
            //
            // AND IT SPLITS THE COUNT, because one of the two things the filter reads is not drawn.
            // A search for a service -- "securitywatch", "payment" -- matches the ADDRESS, and the
            // table shows only the address's last word, so those rows arrive with no visible reason.
            // Saying how many came in each way is what tells a reader the filter did something they
            // can account for; the row's tooltip carries the address itself.
            long byName = typed.isEmpty() ? 0 : shown.stream()
                .filter(row -> endpointName(row).toLowerCase(java.util.Locale.ROOT).contains(typed))
                .count();
            endpointsCount.setText((typed.isEmpty() ? ""
                                    : "Showing " + shown.size() + " — " + byName + " by name, "
                                      + (shown.size() - byName) + " by address. ")
                + rows.size() + " operations declared, " + Endpoints.ENDPOINTS.size()
                + " of them callable from here" + (unclassified == 0 ? "."
                : "; " + unclassified + " carry no audience yet.")
                + " From the declaration, not from a server.");
            endpointsCount.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        }
    }

    /**
     * Whether one row answers what has been typed into the filter box.
     *
     * <p>THE NAME AND THE ADDRESS, and nothing else. The address earns its place: it is what somebody
     * hunting the payment operations types, and the name is only its last word, so a filter without it
     * could not find a service by the service it belongs to.
     *
     * <p>It read the summary, the audience and the read/write column too, and that is what was taken
     * out. A word matched there produced rows with nothing on screen to explain them — "check" returned
     * eighteen, sixteen of which were summaries describing what each operation checks — and a result
     * nobody can account for is worse than a narrower one, because the reader cannot tell it from a
     * broken filter. The summary is still one hover away on the row and one click away in the pane
     * below, which is where reading it belongs; it is not where searching it belongs.
     */
    private static boolean matchesEndpointFilter(Endpoints.Declared row, String wanted) {
        if (wanted.isEmpty())
            return true;
        return (endpointName(row) + " " + row.address())
            .toLowerCase(java.util.Locale.ROOT).contains(wanted);
    }

    /**
     * How a caller kind reads in a sentence.
     *
     * <p>{@code CallerKind.label()} is a word for a column -- "member", "guest", "anonymous" -- and a
     * window that writes "as a anonymous" is a window somebody stops reading carefully.
     */
    private static String callingAs(Endpoints.CallerKind kind) {
        return switch (kind) {
            case MEMBER -> "Calling as a member";
            case GUEST -> "Calling as a guest";
            case ANONYMOUS -> "Calling with no session at all";
        };
    }

    /** Says who the run would go out as, and how many of the checks have anything to say about them. */
    private void showEndpointCaller() {
        if (endpointsCaller == null)
            return;
        Endpoints.CallerKind kind;
        try {
            kind = callerKind();
        } catch (RuntimeException | java.io.IOException noSession) {
            endpointsCaller.setText("No caller: " + noSession.getMessage());
            endpointsCaller.setStyle("-fx-text-fill: " + Theme.muted() + ";");
            endpointsRun.setDisable(true);
            return;
        }
        int says = 0;
        for (Endpoints.EndpointCheck check : Endpoints.checks())
            if (check.expectationFor(kind) != null)
                says++;
        endpointsCaller.setText(callingAs(kind) + " — " + says + " of "
            + Endpoints.checks().size() + " checks declare what that caller must get.");
        endpointsCaller.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        endpointsRun.setDisable(false);
    }

    private javafx.scene.Node buildSweepPanel() {
        Label title = new Label("Every root, and every column, measured and compared");
        title.setWrapText(true);
        title.setStyle("-fx-font-weight: bold;");

        sweepNote = new Label("The CLASSES sweep asks `select count(1) as n from <root>` for every"
            + " entity the model knows, then reports what MOVED since the last recording. There are no"
            + " invariants there: some roots are supposed to answer a visitor, so the verdict is the"
            + " comparison and not an assertion.\n\nThe FIELDS sweep asks every COLUMN of every class"
            + " this caller can read, and that one has a verdict on its first run — the column rules"
            + " say exactly which columns are refused and to whom. Nothing it sends can return a row."
            + " They write different censuses; Record writes whichever ran last — or both of them,"
            + " after Run both.");
        sweepNote.setWrapText(true);
        sweepNote.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        sweepNote.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);

        sweepAnonymous.setSelected(true);
        sweepSignedIn.setSelected(true);
        sweepAnonymous.selectedProperty().addListener((o, was, is) -> syncSweep());
        sweepSignedIn.selectedProperty().addListener((o, was, is) -> syncSweep());
        // AND THE SERVER, which the first version left out and a headless probe caught: everything this
        // panel says depends on the host -- whether a run can start at all, and which census a record
        // would go into. Without these the panel kept whatever it worked out when the window opened, so
        // naming a server left Run disabled under "Name a server above" with one sitting in the box.
        // Both properties, for the reason the Domain panel gives: the box is editable, so picking a
        // remembered server and typing one fire different ones.
        serverBox.valueProperty().addListener((o, was, is) -> syncSweep());
        serverBox.getEditor().textProperty().addListener((o, was, is) -> syncSweep());

        sweepProgress = new Label();
        sweepProgress.setWrapText(true);
        sweepProgress.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        sweepBar = new javafx.scene.control.ProgressBar(0);
        // The panel's full width. A progress bar at its default 150px beside a wrapped sentence reads as
        // a control somebody forgot to lay out, and the whole value of the thing is the proportion it
        // draws — which is easier to judge the wider it is.
        sweepBar.setMaxWidth(Double.MAX_VALUE);
        // AND A MINIMUM HEIGHT, which is not belt and braces: a VBox short of room shrinks its children
        // towards their minimum, a Control's minimum height is zero, and this panel is routinely short of
        // room because two lists below it grow. So the bar laid out at 324 x 0 — present, visible,
        // managed, drawing nothing. Every assertion about it passed; a screenshot is what caught it. The
        // three wrapped labels here already carry this line for the same reason.
        sweepBar.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        // UNMANAGED as well as invisible. Hidden alone, it would hold its own height open for the life of
        // the window, so the panel would carry a blank strip between the buttons and the line under them
        // whenever nothing was running. No stylesheet of its own: the dark theme redefines -fx-accent and
        // -fx-control-inner-background, which is what a ProgressBar draws its fill and its track from.
        showSweepBar(false);
        sweepRun.setOnAction(event -> runSweep());
        fieldsRun.setOnAction(event -> runFieldSweep());
        sweepBoth.setOnAction(event -> runBothSweeps());
        sweepBoth.setTooltip(new Tooltip(
            "Runs the classes sweep, then the fields sweep on the same connection, one after the"
            + " other — never at once: two runs share one session, and a count answered as the other"
            + " run's caller would be written into a census as that caller's answer."
            + "\n\nThe fields leg only starts if the classes leg finished. A run that was refused or"
            + " stopped part way leaves nothing to follow, and starting the second half over a broken"
            + " first half would produce one tab that looks like a result beside one that is not."
            + "\n\nAfter it, Record writes BOTH censuses, because both are this run's."));
        sweepRecord.setOnAction(event -> recordSweep());
        sweepRecord.setDisable(true);
        fieldsStaffOnly.setTooltip(new Tooltip(
            "Ten `comment` columns are refused to everyone outside a verified back office — on"
            + " staging. On production that rule is only WATCHED, and every non-staff read of one adds"
            + " to the running total somebody is waiting to see stay at zero before enforcing it there."
            + "\n\nSo this is off by default. Tick it on a server you know enforces them, where the"
            + " refusal is free to measure."));

        sweepAgainst = new Label();
        sweepAgainst.setWrapText(true);
        sweepAgainst.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        sweepAgainst.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);

        sweepDiff.setPlaceholder(new Label(SWEEP_DIFF_PLACEHOLDER));
        sweepDiff.setMinHeight(80);
        sweepDiff.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(SweepCensus.Difference item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.describe());
                setWrapText(true);
                // A FINDING IS PAINTED AND THE REST IS NOT, because the five reported kinds are the
                // only lines here anybody has to act on. The scoped drift sits in the same list under
                // its own heading row and is deliberately NOT painted as a finding: it is not judged,
                // and a colour would be this panel judging it.
                setStyle(empty || item == null || !item.change().worthReporting()
                         ? "" : "-fx-text-fill: " + Theme.problemInk() + "; -fx-font-weight: bold;");
            }
        });
        VBox.setVgrow(sweepDiff, Priority.ALWAYS);

        sweepDeclaredNote = new Label();
        sweepDeclaredNote.setWrapText(true);
        sweepDeclaredNote.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        sweepDeclaredNote.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        sweepDeclared.setPlaceholder(new Label("Run a sweep to judge it against the declaration."));
        sweepDeclared.setMinHeight(80);
        sweepDeclared.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(DeclaredLine item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.text());
                // WRAP TEXT IS NOT ENOUGH ON ITS OWN, which a headless screenshot showed plainly: a
                // cell's preferred width is its text's, so the list grew a horizontal scrollbar and
                // every finding was cut off mid-sentence -- "Letter — declared back-office, answered
                // a caller with..." . Bound to the list instead, less the scrollbar's own width.
                setWrapText(true);
                prefWidthProperty().unbind();
                prefWidthProperty().bind(list.widthProperty().subtract(24));
                // Re-decided per cell from Theme, like the verdict marks: restyleChrome refreshes the
                // lists on a flip, and a finding left in the other theme's red over a new background
                // is the one thing here hardest to see.
                if (empty || item == null)
                    setStyle("");
                else if (item.finding())
                    setStyle("-fx-text-fill: " + cssOf(Theme.badMark()) + "; -fx-font-weight: bold;");
                else if (item.heading())
                    setStyle("-fx-font-weight: bold;");
                else
                    setStyle("-fx-text-fill: " + Theme.muted() + ";");
            }
        });
        VBox.setVgrow(sweepDeclared, Priority.ALWAYS);

        // A FLOW, NOT A ROW, and the fourth button is what forced the question rather than what broke
        // it: three buttons already wanted 343 pixels in a panel that is 324 when the split is dragged
        // narrow, and an HBox short of space shrinks its children towards their minimum — which for a
        // Button is its text with an ellipsis. "Run classes sweep" became "Run c…" and nothing said so.
        // A FlowPane puts the overflow on a second line instead, where the labels stay readable; at the
        // widths this panel usually has, it lays out identically to the HBox it replaces.
        FlowPane actions = new FlowPane(6, 6, sweepRun, fieldsRun, sweepBoth, sweepRecord);
        // The bar ABOVE the line it counts, and directly under the button that starts it: the eye goes to
        // where it pressed, and the sentence underneath then qualifies the picture rather than the
        // picture arriving as an afterthought below the prose.
        VBox box = new VBox(6, title, sweepNote, sweepAnonymous, sweepSignedIn, fieldsStaffOnly,
                            actions, sweepBar, sweepProgress, sweepAgainst, sweepDiff,
                            sweepDeclaredNote, sweepDeclared);
        box.setPadding(new Insets(10));
        box.setMinWidth(0);
        sweepDiff.setMinWidth(0);
        sweepDeclared.setMinWidth(0);
        syncSweep();
        return box;
    }

    /**
     * How far the run has got, as a fraction and as a sentence — one statement in two forms.
     *
     * <p>A method rather than two lines inside the worker's {@code runLater}, and the reason is that this
     * is the only part of the bar that moves. Everything else about it — that it appears, where it sits,
     * that every ending removes it — can be checked without a server; the arithmetic cannot, because a
     * step needs one. Here, a check can call it with 300 of 548 and read back both the fraction and the
     * words, so the denominator is pinned and the two cannot drift apart.
     *
     * <p>{@code counted} is read now rather than copied when the step finished, which is what the line
     * it replaces did: the three tallies are a running total and the point of them is to be current.
     */
    private void sweepCounted(int done, int total, int[] counted) {
        sweepBar.setProgress(total <= 0 ? 0 : done / (double) total);
        sweepProgress.setText(done + " of " + total + " counted — " + counted[0] + " answered, "
                              + counted[1] + " refused, " + counted[2] + " absent, "
                              + sweptBroke + " broke");
    }

    /**
     * Puts the bar on screen at zero, or takes it away entirely.
     *
     * <p>Taken AWAY rather than left full at the end. A finished bar sitting at 100% is the one state a
     * progress bar cannot describe: it looks identical to a run that is still going and happens to be
     * nearly done, and the sentence under it already says what the run came to. Nothing on screen should
     * have to be read twice to find out whether it is live.
     */
    private void showSweepBar(boolean showing) {
        sweepBar.setVisible(showing);
        sweepBar.setManaged(showing);
        if (!showing)
            sweepBar.setProgress(0);
    }

    /**
     * Says what a run would ask, and whether it can be asked at all, before anybody presses anything.
     *
     * <p>The terminal prints the size of a sweep BEFORE the run, on the grounds that an operator who
     * learns it from the wait has already spent it. The same applies here with more force: a window
     * gives no hint that 274 counts are in flight.
     */
    private void syncSweep() {
        if (sweepProgress == null)
            return;
        // Resolved ONCE and handed down. sweepSlots() opens the session cache, which takes its lock
        // and may REWRITE the file to prune expired slots; this method runs on every keystroke in the
        // server box, and it used to do that twice per stroke -- here and again inside sayCensusAge.
        List<String> slots = sweepSlots();
        int entities = DomainModelDescription.classes(KbsDataSource.ID).size();
        String blocked = null;
        if (!sweepAnonymous.isSelected() && !sweepSignedIn.isSelected())
            blocked = "Pick at least one caller: with neither, a sweep asks nothing at all.";
        else if (sweepSignedIn.isSelected() && slots.isEmpty() && !sweepAnonymous.isSelected())
            blocked = "No slot holds a live session, so there is no signed-in caller to ask as."
                      + " Sign in, or ask as a caller with no session.";
        else if (entities == 0)
            blocked = "The domain model is not loaded, so there is no root to ask about.";
        else if (windowServer() == null)
            blocked = "Name a server above: a sweep asks one, and its census belongs to that host alone.";
        // A SCENARIO COUNTS AS A RUN. The mutex is scenarioRunning, which runSweep takes as well, and
        // this is the half that was missing: without it the Sweep button stayed live while a scenario
        // was running, and pressing it would have put two runs on one connection -- the identity leak
        // through CallerSession.restore that the mutex exists to prevent.
        if (blocked == null && scenarioRunning && !sweepRunning)
            blocked = "A scenario is running. One run at a time: both sign in on the same connection.";
        sweepRun.setDisable(sweepRunning || blocked != null);
        // THE SAME CONDITION, because the same things stop it: one run at a time on one connection, a
        // caller to ask as, a model to ask about, and a host whose census it belongs to. A second
        // button left live under a reason the first one was disabled for is the gap the mutex exists
        // to close, reopened in the UI.
        fieldsRun.setDisable(sweepRunning || blocked != null);
        // AND THE SAME AGAIN for the button that runs both, which is two runs and not a third kind of
        // one: anything that stops either leg stops it.
        sweepBoth.setDisable(sweepRunning || blocked != null);
        // NEITHER BRANCH WRITES OVER A RUN. The prediction already stood aside; the refusal did not, so
        // clearing the server box while 548 counts were in flight replaced the countdown with "Name a
        // server above" — over a run that was still going, against the host it froze when it started.
        // With a bar underneath the words that is no longer merely untidy: the two would contradict each
        // other on screen. What a run in flight needs said about it is what it is doing.
        if (sweepRunning) {
            sayCensusAge(slots);
            return;
        }
        if (blocked != null)
            sweepProgress.setText(blocked);
        else {
            int steps = sweepStepCount(entities, slots);
            sweepProgress.setText(steps + " counts — " + entities + " roots over "
                + describeSweepCallers(slots)
                + ". Some are over millions of rows. Start it deliberately; this is not a check to put"
                + " in a loop.");
        }
        sayCensusAge(slots);
    }

    /**
     * How many counts a run would be — the same arithmetic for the line that predicts it and the one
     * that counts it down.
     *
     * <p>Not {@code scenario.probes().size()}, which was the first spelling and is wrong the moment
     * there is more than one caller: the signed-in probe is ONE probe asked once per slot, so a
     * two-slot run has more steps than probes. The two lines disagreeing would mean a progress line
     * that stops at "137 of 137" with 137 still to go, or runs past its own total.
     *
     * <p>Exact rather than an estimate, because a swept probe names no arm — {@code Probe.audience} is
     * null for every one of them — so no step is skipped as inapplicable the way a curated catalogue's
     * front-office probe is for a back-office caller.
     */
    private int sweepStepCount(int entities, List<String> slots) {
        return entities * ((sweepAnonymous.isSelected() ? 1 : 0)
                           + (sweepSignedIn.isSelected() ? slots.size() : 0));
    }

    /** Which callers a run would ask as, in words rather than as two booleans. */
    private String describeSweepCallers(List<String> slots) {
        boolean signedIn = sweepSignedIn.isSelected() && !slots.isEmpty();
        if (signedIn && sweepAnonymous.isSelected())
            return "the signed-out caller and " + String.join(", ", slots);
        if (signedIn)
            return String.join(", ", slots);
        // Said rather than silently dropped: the box is ticked and there is nobody to ask as, so a run
        // that quietly swept only the signed-out half would answer a narrower question under the name
        // of the wider one -- which is the fault the terminal's own --anonymous-only line exists for.
        return "the signed-out caller"
               + (sweepSignedIn.isSelected() ? " only — no slot holds a live session" : "");
    }

    /** Every slot holding a live session, which is what a sweep asks as unless told otherwise. */
    private List<String> sweepSlots() {
        try {
            return new SessionCache(Path.of("conf")).slots(System.currentTimeMillis())
                .stream().map(SessionCache.Slot::name).toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    /** Which census a record would go into, and how old what is in it is. */
    /**
     * Which host's census a sweep over these slots belongs to.
     *
     * <p>One method and not two readings of the same rule, for the reason {@code SweepCensus.answerFor}
     * is one method: the run writes the file and the line above the button says which file that will be,
     * and a panel whose prediction and whose write disagreed would record a measurement under a name
     * nobody chose. The rule itself lives in {@code ScenarioRunner.serverForSlots} — a slot's own server
     * wins over the box, because a session is minted for one host — so this adds only the label.
     */
    private String censusHostLabel(List<String> slots, ServerEndpoint box) {
        ServerEndpoint where = ScenarioRunner.serverForSlots(slots == null ? List.of() : slots,
            Path.of("conf"), box, System.currentTimeMillis());
        return where == null ? null : ServerEndpoint.hostLabel(where.describe());
    }

    /** For the callers that are not the per-keystroke path and have no slot list to hand. */
    private void sayCensusAge() {
        sayCensusAge(sweepSlots());
    }

    private void sayCensusAge(List<String> slots) {
        if (sweepAgainst == null)
            return;
        // A RUN'S SUMMARY OUTRANKS THIS. One label carries two things: before a run, which census a
        // record would go into; after one, what the diff found. finishSweep calls syncSweep to settle
        // the controls, and without this line that call painted the census age over the finding count
        // and over "this diff is over a run that STOPPED" -- the two sentences the panel exists to say.
        // runSweep clears sweptAnswers before each run, so the pre-run text comes back on its own.
        if (!sweptAnswers.isEmpty())
            return;
        ServerEndpoint endpoint = windowServer();
        String host = censusHostLabel(
            sweepSignedIn != null && sweepSignedIn.isSelected() ? slots : List.of(), endpoint);
        if (host == null) {
            sweepAgainst.setText("");
            censusAgeHost = null;
            return;
        }
        // The census file is re-read only when the host changes, for the reason refreshCensus is
        // guarded the same way: this runs per keystroke, and a file read per character typed is work
        // nobody asked for.
        if (host.equals(censusAgeHost))
            return;
        censusAgeHost = host;
        try {
            SweepCensus census = new SweepCensus(Path.of("conf"), host);
            java.util.Map<String, SweepCensus.Answer> recorded = census.load();
            sweepAgainst.setText((recorded.isEmpty()
                ? "Nothing recorded for " + host + " yet, so a first run has nothing to compare with."
                  + " Recording one makes the NEXT run the one that can report movement."
                : "Against " + census.file() + " — " + recorded.size() + " answers, "
                  + spreadOf(recorded) + ".") + sharedCensusCaveat(host));
        } catch (Exception e) {
            censusAgeHost = null;   // unread is not "already said", so the next sync tries again
            sweepAgainst.setText("The census for " + host + " could not be read: " + e.getMessage());
        }
    }

    /**
     * Said on screen because the label is a CLASSIFICATION, not a server.
     *
     * <p>{@code ServerEndpoint.hostLabel} answers "local" for localhost, 127.0.0.1, ::1 and anything
     * under .localhost or .test, and "staging" for any host whose name contains "staging" — it was
     * written to decide "is this production?", and the census borrowed it for a file name. So two
     * different local databases share one census: a diff between them is a list of findings about
     * nothing, and — the direction that matters — a genuinely open root on one can read as UNCHANGED
     * because the other happened to record the same number. Keying the census on host and port would
     * be the fix, and it is {@code hostLabel}'s to make rather than this panel's. Until then the panel
     * says so, because a census presented as this server's when it is every local server's is the
     * stale-number failure in another shape.
     */
    private static String sharedCensusCaveat(String host) {
        return "local".equals(host)
               ? "  Note: every local server shares this census — hostLabel does not keep the port."
               : "";
    }

    /**
     * What a swept step is shown as.
     *
     * <h3>Why there IS a verdict column, when a generated probe carries no invariant</h3>
     *
     * <p>Because the verdict does not come from the probe. A sweep probe asks {@code count(1)} and asserts
     * nothing — that is what this column said for as long as it was absent. The DECLARATION asserts: it
     * says what each root should be readable by, and a measured answer either agrees with it or does not.
     * So the column is the join, one row at a time, in the table the eye is already on, rather than only
     * in the two summary blocks below it.
     *
     * <p>The judgement is {@code VisibilityDeclaration}'s and never restated here — the same rule the
     * census column and {@code VisibilityMark} keep, for the reason {@code VisibilityMark}'s javadoc
     * gives. What this file decides is the WORDS and the mark, which is a rendering and not an opinion.
     */
    // PACKAGE-PRIVATE, with SWEEP_VERDICT_COLUMN, SWEEP_ICON_COLUMN, SweptMark and sweepVerdictOf, for
    // the same reason VISITOR_ITEM is: a check that re-spelled any of them would pass on the day one
    // changed, which is the day it is needed. Nothing outside this package sees them.
    static final String[] SWEEP_COLUMNS = {"root", "caller", "answer", "visibility", "ms"};

    /** Which of {@link #SWEEP_COLUMNS} carries the mark, found by name so reordering them cannot lie. */
    static final int SWEEP_VERDICT_COLUMN = List.of(SWEEP_COLUMNS).indexOf("visibility");

    /**
     * Which of {@link #SWEEP_COLUMNS} carries the ICON — the same one the class list draws.
     *
     * <p>Beside the NUMBER and not beside the root, for the reason the class list's own cell gives:
     * the pair is one statement, "expected closed, read 49,667", and a glyph at the far left of the
     * row would be read against the root's name instead. The two views now say the same thing in the
     * same picture, which is what stops a reader from learning one vocabulary per panel.
     */
    static final int SWEEP_ICON_COLUMN = List.of(SWEEP_COLUMNS).indexOf("answer");

    /**
     * What one swept row needs to draw its mark — the inputs, not the picture.
     *
     * <h3>Why the inputs and not the {@link VisibilityMark.Mark}</h3>
     *
     * <p>Because a row is built on the SWEEP'S WORKER THREAD, and a Mark holds a live JavaFX Node.
     * Constructing scene-graph objects off the FX thread is the kind of thing that works until the day
     * it does not, and a sweep is 411 steps long. Held as four plain values and turned into a Mark by
     * the cell factory, on the FX thread, at the moment the row is actually drawn.
     *
     * @param caller the slot, or null for the caller with no session — chosen exactly as
     *               {@code sweepVerdictOf} chooses it, so the icon and the sentence beside it can
     *               never take different branches of the declaration
     */
    record SweptMark(String entity, String caller, VisibilityDeclaration.Arm arm,
                     SweepCensus.Answer answer) {

        /**
         * One step's inputs, with the ANONYMOUS probe mapped to the caller with no session.
         *
         * <p>A factory and not four arguments at the call site, because this mapping is the one place
         * the icon could take a different branch of the declaration from the sentence beside it. The
         * anonymous probe is asked by a signed-out caller whatever slot the step is labelled with —
         * {@code sweepVerdictOf} switches on exactly the same flag, and a check pins the two together
         * by calling this.
         */
        static SweptMark of(String entity, String slot, boolean anonymous,
                            VisibilityDeclaration.Arm arm, SweepCensus.Answer answer) {
            return new SweptMark(entity, anonymous ? null : slot, anonymous ? null : arm, answer);
        }

        VisibilityMark.Mark draw(VisibilityDeclaration declaration) {
            return VisibilityMark.of(declaration, entity, caller, arm, answer);
        }
    }

    /**
     * Runs the sweep off the FX thread, into the results table and the diff.
     *
     * <p>Takes the SAME mutex a scenario does, and for the same reason: {@code ClientRuntime} wraps this
     * process's single bus, so a statement started during a sweep would close the bus the sweep is using
     * and both would call {@code CallerSession.restore} on one session — a root could then be counted as
     * the statement's caller while the table reported the sweep's, which is the identity leak this window
     * is arranged against.
     */
    /**
     * Both sweeps from one press: the classes run, then the fields run once it has finished.
     *
     * <p>ONE AFTER THE OTHER, never at once, and that is not tidiness. Both legs sign in on the same
     * connection and {@code sweepRunning} is the mutex that keeps two runs off it — two threads calling
     * {@code CallerSession.restore} on one session can have a count answered as the OTHER run's caller
     * and then written into a census as that caller's answer, which is a wrong number in an audit file
     * that outlives the window. So this queues; it does not fork.
     *
     * <p>It starts nothing itself. {@code runSweep} refuses on its own terms — another run in flight,
     * no caller, no model, a precondition missing — and says why in the line under the buttons. If it
     * did not start, nothing is queued and the press did exactly what the classes button would have.
     * Reading {@code sweepRunning} back is how that is known, because those refusals are early returns
     * rather than a result.
     */
    private void runBothSweeps() {
        bothQueued = true;
        runSweep();
        if (!sweepRunning)
            bothQueued = false;
    }

    private void runSweep() {
        // NOT LEFT TO THE BUTTON. A disabled button is a statement about the last time something
        // called syncSweep, and this mutex is what keeps two runs off one connection -- where both
        // threads call CallerSession.restore on one session and a count can be answered as the other
        // run's caller, then written into the census as the answer for a caller with no session. A
        // wrong number in an audit file outlives the window, so the flag is read here as well.
        if (scenarioRunning || sweepRunning) {
            sweepProgress.setText("✖ Another run is in flight. One at a time: both sign in on the"
                                  + " same connection.");
            return;
        }
        List<DomainClass> classes = DomainModelDescription.classes(KbsDataSource.ID);
        List<String> entities = classes.stream().map(DomainClass::getName).toList();
        List<String> slots = sweepSignedIn.isSelected() ? sweepSlots() : List.of();
        Scenario scenario;
        try {
            // Built HERE and never registered, from the model this process has actually loaded. See the
            // panel's own javadoc, and EntitySweep.scenario, which refuses an empty model rather than
            // reporting a clean run over nothing.
            scenario = EntitySweep.scenario(entities, slots, sweepAnonymous.isSelected());
        } catch (RuntimeException e) {
            sweepProgress.setText("✖ " + e.getMessage());
            return;
        }
        ServerEndpoint asked = windowServer();
        String missing = ScenarioRunner.missingPreconditions(scenario, Path.of("conf"), asked,
                                                             System.currentTimeMillis());
        if (missing != null) {
            sweepProgress.setText("✖ " + missing);
            return;
        }
        sweepRunning = true;
        lastRun = LastRun.CLASSES;
        setBusy(true);
        syncRerun();
        takeRunMutex(true);
        sweepRun.setDisable(true);
        fieldsRun.setDisable(true);
        sweepBoth.setDisable(true);
        // Cleared before the run and not after it: what is on screen must never be a mixture of this
        // run's rows and the last one's, and a run that breaks part way leaves the half it reached.
        sweptAnswers.clear();
        sweepDeclared.getItems().clear();
        sweepDeclaredNote.setText("");
        sweptEntities = java.util.Set.copyOf(entities);
        sweptBroke = 0;
        sweptPlanned = sweepStepCount(entities.size(), slots);
        // At zero, and after every refusal above has had its chance to return: a bar that appeared and
        // then vanished because the run could not start would be the panel flickering an answer it
        // already knew.
        sweepBar.setProgress(0);
        showSweepBar(true);
        // THE HOST THE RUN ASKS, not the one in the box, and through the same method as the line that
        // predicted it above the button. KbsCli.sweep takes its host from the same rule.
        sweptHost = censusHostLabel(slots, asked);
        // READ BEFORE THE RUN and off the same cache the run will read. The verdict column and the
        // declaration block both need it, and asking afterwards would be asking a cache that the run
        // itself cannot have changed but a second window could have.
        java.util.Map<String, VisibilityDeclaration.Arm> armsOfThisRun = new java.util.LinkedHashMap<>();
        java.util.Map<String, String> armCodesOfThisRun = new java.util.LinkedHashMap<>();
        // The same rule as KbsCli.sweep: a cart-link session is the guest arm, not a member (Arm.codeForSession).
        ScenarioRunner.confirmedArmCodes(scenario, Path.of("conf")).forEach((slot, code) -> {
            armCodesOfThisRun.put(slot, code);
            VisibilityDeclaration.Arm arm = VisibilityDeclaration.Arm.ofCode(code);
            if (arm != null)
                armsOfThisRun.put(slot, arm);
        });
        sweptArms = java.util.Map.copyOf(armsOfThisRun);
        sweptArmCodes = java.util.Map.copyOf(armCodesOfThisRun);
        sweepDiff.getItems().clear();
        // Put back, because a fields run swaps in one saying this list is not where it reports. Every
        // finishing path of a classes sweep sets its own, but a run that never finishes -- a server
        // that refuses the connection -- sets none, and then an empty list would still be telling the
        // operator to look below for a sweep that reports right here.
        sweepDiff.setPlaceholder(new Label(SWEEP_DIFF_PLACEHOLDER));
        sweepRecord.setDisable(true);

        ResultView view = targetView(false);
        // sweepStepCount and not probes().size(): the signed-in probe is ONE probe asked once per
        // slot, so the two disagree the moment more than one caller is named. Its javadoc says why.
        view.statement = "sweep — " + sweepStepCount(entities.size(), slots) + " counts over "
                         + entities.size() + " roots\n\n" + askedOn(sweptHost, null);
        view.statementIsExecutable = false;
        view.origin = ResultOrigin.NONE;
        view.originLive = false;
        view.showStatement(showStatement.isSelected());
        running(view, "classes", "running…", "Counting every root in the model…");

        long now = System.currentTimeMillis();
        List<String[]> rows = new java.util.ArrayList<>();
        // KEYED ON THE ROW ARRAY, by IDENTITY, and not on its index. A TableView sorts its items list
        // in place, so a cell's index is a position in whatever order the operator last clicked a
        // header into -- an icon looked up by index would follow the sort and the number would not.
        java.util.Map<String[], SweptMark> marks = new java.util.IdentityHashMap<>();
        int[] counted = {0, 0, 0};   // answered, refused, absent
        int total = sweepStepCount(entities.size(), slots);
        ServerEndpoint windowEndpoint = asked;
        Thread worker = new Thread(() -> {
            String failure = null;
            try {
                ScenarioRunner.run(scenario, Path.of("conf"), windowEndpoint, KbsDataSource.ID,
                    timeoutMillis, java.util.Map.of(),
                    endpoint -> KbsCliUiVariablesResolver.connect(endpoint, timeoutMillis),
                    outcome -> {
                        // THE SAME MAPPING THE TERMINAL USES, not a second reading of it here: the two
                        // front ends write into one file, and a window that spelled a refusal
                        // differently would make every root read as RECLASSIFIED on the first run
                        // after switching. See SweepCensus.answerFor.
                        SweepCensus.Answer answer = SweepCensus.answerFor(outcome, now);
                        String key = SweepCensus.keyFor(outcome.step().probe().name(),
                                                        outcome.step().caller());
                        if (answer != null)
                            sweptAnswers.put(key, answer);
                        if (SweepCensus.brokeInTheTool(outcome))
                            sweptBroke++;
                        else if (answer != null && answer.answered())
                            counted[0]++;
                        else if (answer != null && SweepCensus.ABSENT.equals(answer.outcome()))
                            counted[2]++;
                        else if (answer != null)
                            counted[1]++;
                        VisibilityDeclaration.Arm arm = armOf(outcome.step().caller());
                        String[] row = sweepRowOf(declaration, arm, outcome, answer);
                        rows.add(row);
                        String entity = EntitySweep.entityOf(outcome.step().probe().name());
                        // A step that is not a sweep probe gets no entry, so its cell draws no icon --
                        // the declaration has nothing to say about it and a glyph would be an opinion
                        // it does not hold.
                        if (entity != null)
                            marks.put(row, SweptMark.of(entity, outcome.step().caller(),
                                                        outcome.step().probe().anonymous(),
                                                        arm, answer));
                        int done = rows.size();
                        Platform.runLater(() -> sweepCounted(done, total, counted));
                    });
            } catch (Exception e) {
                failure = String.valueOf(e.getMessage());
            }
            String refusal = failure;
            // TAKEN IN THE WORKER and not in finishSweep, which runs whenever the FX thread next gets
            // to it: a queue the window is busy draining would be added to the run's time and reported
            // as the server being slow. `now` is this run's own start -- the same instant the census
            // stamps its answers with -- so connecting and signing each caller in is counted, which is
            // exactly where a server that has just restarted shows up.
            long took = System.currentTimeMillis() - now;
            Platform.runLater(() -> finishSweep(view, rows, marks, refusal, counted, took));
        });
        worker.setDaemon(true);
        worker.start();
    }

    /** One swept step as a row: what was asked, by whom, what came back, and what that is against the
     *  declaration. */
    private static String[] sweepRowOf(VisibilityDeclaration declaration,
                                       VisibilityDeclaration.Arm arm,
                                       ScenarioRunner.Outcome outcome, SweepCensus.Answer answer) {
        String entity = EntitySweep.entityOf(outcome.step().probe().name());
        return new String[]{
            entity == null ? outcome.step().probe().name() : entity,
            outcome.step().callerLabel(),
            answer == null
                // A step with no answer is a step this tool failed on, or one it never asked. Shown as
                // what it was rather than as a blank: a blank in a column of counts reads as zero.
                ? outcome.status().name() + (outcome.note() == null ? "" : ": " + outcome.note())
                : readAnswer(answer),
            sweepVerdictOf(declaration, entity, outcome.step().probe().anonymous(), arm, answer),
            outcome.status() == ScenarioRunner.Status.SKIPPED ? "" : String.valueOf(outcome.millis())};
    }

    /**
     * One row's verdict against the declaration, in the words the mark colours itself from.
     *
     * <p>Every verdict here is {@link VisibilityDeclaration}'s, asked for by the same two methods the
     * terminal and the two summary blocks ask: {@code verdictFor} for a caller with no session,
     * {@code clientVerdictFor} for a signed-in one. Nothing in this method decides whether something is
     * wrong — it decides how to say it in a table cell.
     *
     * <p>A step that measured NOTHING is marked unjudged and says so. It must not be blank: a blank cell
     * in a column where every other row carries a tick reads as the one thing it is not, agreement.
     */
    static String sweepVerdictOf(VisibilityDeclaration declaration, String entity,
                                 boolean anonymous, VisibilityDeclaration.Arm arm,
                                 SweepCensus.Answer answer) {
        if (entity == null)
            return "";   // not a sweep probe at all, so the declaration has nothing to say about it
        if (answer == null)
            return UNJUDGED_MARK + " nothing measured, so nothing judged";
        if (SweepCensus.ABSENT.equals(answer.outcome()))
            // NOT a refusal, and never green: the model names a table the database does not have, which
            // is a finding about the MODEL and says nothing at all about who may read it.
            return UNJUDGED_MARK + " the database does not have this table";
        String audience = audienceOf(declaration, entity);
        if (anonymous)
            return switch (declaration.verdictFor(entity, answer.answered())) {
                case ALLOWED -> SUCCESS_MARK + " declared public, and it answered";
                case VIOLATES -> PROBLEM_MARK + " declared " + audience + ", answered a caller with"
                                 + " no session";
                case CLOSED -> SUCCESS_MARK + " declared " + audience + ", and it refused";
                // The opposite finding from CLOSED, not a stronger form of it: a public page has lost
                // its read.
                case REFUSED_THOUGH_PUBLIC -> PROBLEM_MARK + " declared public, and it REFUSED — the"
                                              + " pages reading it do not work";
                case NOT_JUDGED -> UNJUDGED_MARK + " its own scope governs this root";
                case UNDECLARED -> UNJUDGED_MARK + " nobody has said what may read it";
            };
        String who = arm == null ? "this caller" : "this " + arm.code() + " caller";
        return switch (declaration.clientVerdictFor(entity, answer.answered(), arm)) {
            case SERVED_TO_A_CLIENT -> PROBLEM_MARK + " declared " + audience + ", which " + who
                                       + " is outside — and it answered";
            case CLOSED_TO_CLIENTS -> SUCCESS_MARK + " declared " + audience + ", which " + who
                                      + " is outside, and it refused";
            case ALLOWED_TO_A_CLIENT -> SUCCESS_MARK + " declared " + audience + ", which " + who
                                        + " is inside, and it answered";
            case REFUSED_THOUGH_PERMITTED -> PROBLEM_MARK + " declared " + audience + ", which " + who
                                             + " is inside — and it REFUSED, so the page reading it"
                                             + " does not work";
            case NOT_JUDGED -> UNJUDGED_MARK + " declared " + audience
                               + (arm == null ? " — no arm was recorded for this caller, so only"
                                                + " `none` and `server` are judged"
                                              : " — not judged for a " + arm.code() + " caller");
            case UNDECLARED -> UNJUDGED_MARK + " nobody has said what may read it";
        };
    }

    /** Shows the run, then the diff against what was recorded for this host. */
    /**
     * How long a run took, in the units somebody comparing two runs reads it in.
     *
     * <p>THREE BANDS, because one would be wrong at both ends. Milliseconds while a run is too quick
     * for a fraction to carry information; seconds to one decimal while the whole number is still small
     * enough for that decimal to be worth printing; minutes and seconds past that, because "254.3 s" is
     * a number the reader has to divide before it tells them anything, and the thing they want to know
     * is whether this run was like the last one.
     *
     * <p>The seconds band is entered on the ROUNDED second, not the raw milliseconds, so 59,950 ms
     * cannot come out as "60.0 s" — a band boundary that prints a number belonging to the next band is
     * the same off-by-one that put a full progress bar over a run that was still going.
     *
     * <p>{@link java.util.Locale#ROOT} and not the default: a decimal separator that follows the
     * machine's language would make two runs recorded on two machines compare by eye as different
     * numbers.
     */
    /**
     * The line saying where a run was asked — and, once it has finished, how long it took.
     *
     * <p>ONE function for both spellings, because the ending finds that line again by matching the text
     * the start wrote. Two literals that merely agree today would come apart the first time either was
     * reworded, and the symptom is silent: a statement block that simply stops reporting the time.
     *
     * <p>HERE and not on the tab, which was the first attempt. A tab says which result it is holding
     * and a sweep's tally already fills it past what the strip can draw; the duration is read once,
     * after a run that felt slow, and that is a moment with the statement block open in front of you.
     *
     * <p>Appending rather than rebuilding means a second ending over one start would append twice.
     * Nothing can: every ending is preceded by a run, and every run writes this line afresh.
     */
    private static String askedOn(String host, String took) {
        return "asked on " + (host == null ? "(no server selected)" : host)
               + (took == null ? "" : " — " + took);
    }

    static String elapsedLabel(long millis) {
        // A negative elapsed means the clock moved, not that the run took less than no time. Said
        // rather than printed as "-3 ms", which reads as a measurement.
        if (millis < 0)
            return "?";
        if (millis < 1000)
            return millis + " ms";
        long seconds = Math.round(millis / 1000d);
        if (seconds < 60)
            return String.format(java.util.Locale.ROOT, "%.1f s", millis / 1000d);
        return seconds / 60 + " min " + seconds % 60 + " s";
    }

    private void finishSweep(ResultView view, List<String[]> rows,
                             java.util.Map<String[], SweptMark> marks, String refusal,
                             int[] counted, long elapsedMillis) {
        results.getSelectionModel().select(view.tab);
        view.showRows();
        String tally = counted[0] + " answered, " + counted[1] + " refused, " + counted[2]
                       + " absent from the database, " + sweptBroke + " broke";
        // INTO THE LINE THAT ALREADY SAYS WHERE THIS RAN, beside the host: "asked on staging -- 4 min
        // 12 s". The tab carries the tally and is clipped from the right as it is, and a duration is
        // not what anybody is scanning the tabs for -- it is what they look up afterwards, about one
        // run, with the statement block in front of them.
        view.statement = view.statement.replace(askedOn(sweptHost, null),
                                                askedOn(sweptHost, elapsedLabel(elapsedMillis)));
        view.showStatement(showStatement.isSelected());
        // A RUN THAT PRODUCED NOTHING AT ALL has its own ending: there is no result to judge, so the
        // refusal IS the message and sweepVerdict is never asked for one.
        boolean nothingRan = refusal != null && rows.isEmpty();
        if (nothingRan) {
            view.clearRows();
            settled(view, "classes", "refused");
            describe(view, PROBLEM_MARK + " " + refusal);
        } else {
            show(view, new Result(SWEEP_COLUMNS, rows, rows.size() + " step"
                 + (rows.size() == 1 ? "" : "s") + " — " + tally, SWEEP_VERDICT_COLUMN,
                 SWEEP_ICON_COLUMN, java.util.Map.copyOf(marks)));
            settled(view, "classes", refusal == null ? tally : "stopped at " + rows.size());
        }
        // READ BEFORE THE BAR IS WRITTEN, which is the order this used to be in backwards. These two
        // panels are what work out whether anything is WRONG; a bar written before them could only
        // ever have reported the tally -- how many answered and how many refused -- which says
        // nothing about whether any of those answers should have been given.
        DiffTally moved = showSweepDiff(refusal != null);
        DeclarationTally judged = showSweepDeclaration(refusal != null);
        if (!nothingRan)
            describe(view, sweepVerdict(moved, judged, refusal, rows.size(), tally));
        // HERE, because this is the sweep's settled(): a refusal, a run that stopped part way and a run
        // that finished all arrive through it, so there is no ending that leaves a bar behind.
        showSweepBar(false);
        sweepRunning = false;
        setBusy(false);
        syncRerun();
        takeRunMutex(false);
        // THE SECOND LEG, after the mutex is released rather than before: runFieldSweep takes the same
        // mutex and would refuse itself. And only when this leg actually produced a run — a refusal, or
        // a run that stopped before it sent anything, leaves nothing worth following, and the fields leg
        // would put a tab that looks like a result beside one that is not.
        if (bothQueued) {
            bothQueued = false;
            if (refusal == null && !nothingRan) {
                // PIN WHAT THIS LEG JUST PRODUCED, or the next one lands on top of it: targetView
                // reuses the tab in front unless it is pinned, so one press would make two results and
                // show one. Pin is already the window's word for "do not reuse this tab" — taking it
                // here is one rule doing two jobs rather than a second rule that happens to agree.
                // It is also visibly undone: the toggle is on screen, saying Pinned.
                boolean wasPinned = view.pinned;
                view.pinned = true;
                syncPin(view);
                runFieldSweep();
                // BOTH censuses are this run's now. runFieldSweep has just said FIELDS, which is true of
                // the leg and wrong about the press.
                if (sweepRunning)
                    lastRun = LastRun.BOTH;
                else {
                    // The second leg never started, so nothing is coming for this tab. A pin the press
                    // did not need is a pin the next ordinary run would trip over, having never been
                    // asked for.
                    view.pinned = wasPinned;
                    syncPin(view);
                }
            }
        }
    }

    /**
     * What a finished sweep says in one line — and therefore what colour the bar is.
     *
     * <h3>Three states, and why two would be wrong</h3>
     *
     * <p>{@code styleStatus} already paints a message starting with {@link #PROBLEM_MARK} as a red
     * badge and one starting with {@link #SUCCESS_MARK} as a green one, so this method chooses nothing
     * but words. The choosing is the whole of it:
     *
     * <ul>
     *   <li><b>Red</b> — something to look at NOW: a class with no row in the declaration (the one
     *       thing {@code kbs sweep} calls a refusal rather than a finding, and exits 2 on), a pair that
     *       OPENED or WIDENED and is a finding, a step that broke, or a run that stopped.</li>
     *   <li><b>Green</b> — the run was complete, every caller judged, and it found nothing: no
     *       finding, nothing moved, against a census there WAS to compare with.</li>
     *   <li><b>Plain</b> — everything else, with the text saying which. The standing findings
     *       unchanged, a half nobody swept, a slot with no arm, a first census.</li>
     * </ul>
     *
     * <h3>Why red is not simply "there are findings"</h3>
     *
     * <p>Because there are 82 of them today and they are not going to stop being there this week.
     * {@code showSweepDeclaration}'s own javadoc states the rule this follows — "a control that shouts
     * about known state has no signal left for new state" — and a badge that is red on every run is
     * the same failure wearing a colour. The standing count is said in WORDS on every run, where it
     * cannot be mistaken for either an alarm or an all-clear.
     *
     * <h3>Why green is not simply "no findings"</h3>
     *
     * <p>{@code Theme.successBackground} states that one: marking only what is bad teaches people to
     * read the absence of red as success, and the absence of red is also what a run that measured
     * nothing looks like. So green requires that the run LOOKED — both halves swept, an arm confirmed
     * for every slot that answered, nothing broken, nothing absent, and a census to compare against.
     * On this codebase today green is unreachable, and that is the honest reading rather than a
     * defect: the plain bar, with its count, is what a good run currently looks like.
     *
     * <h3>Against the CLI</h3>
     *
     * <p>Red is the window's version of {@code kbs sweep} exiting non-zero, with one deliberate
     * difference: the CLI exits 1 on ANY reported movement, a root that CLOSED included. A badge that
     * reddened when a control started working would teach the colour to mean "something changed", and
     * then it would have nothing left to say when something broke. A closing root is reported in the
     * diff panel and named in this line; it is not painted as a fault.
     */
    String sweepVerdict(DiffTally moved, DeclarationTally judged, String refusal,
                        int steps, String tally) {
        java.util.Set<String> newlyOpen = new java.util.LinkedHashSet<>(moved.opened());
        newlyOpen.retainAll(judged.findingKeys());
        StringBuilder said = new StringBuilder();

        if (refusal != null)
            said.append(PROBLEM_MARK).append(" The run stopped after ").append(steps)
                .append(steps == 1 ? " step" : " steps").append(": ").append(refusal)
                .append(" — what is below is part of a run, not a result.");
        else if (judged.undeclared() > 0)
            said.append(PROBLEM_MARK).append(' ').append(judged.undeclared())
                .append(judged.undeclared() == 1 ? " class in the model has" : " classes in the model"
                        + " have")
                .append(" NO ROW in the declaration, so nobody has said what may read ")
                .append(judged.undeclared() == 1 ? "it." : "them.");
        else if (!newlyOpen.isEmpty())
            // THE PAIR FIRST when there is one, because the bar is a single line that ellipsises and
            // the name is the only part somebody can act on. Said last, it was the half that got cut:
            // "1 root/caller pair is open to a caller the declaration puts outside it, and was not…".
            // The whole message is a hover away either way, but a bar that has to be hovered to say
            // WHICH root is a bar that reports an alarm and withholds the address.
            said.append(PROBLEM_MARK).append(' ')
                .append(newlyOpen.size() == 1
                        ? newlyOpen.iterator().next() + " is"
                        : newlyOpen.size() + " pairs are")
                .append(newlyOpen.size() == 1 ? " open to a caller outside its audience, and "
                                              : " open to a caller outside their audience, and ")
                .append(newlyOpen.size() == 1 ? "was refused last time." : "were refused last time: "
                        + String.join(", ", newlyOpen) + ".");
        else if (sweptBroke > 0)
            said.append(PROBLEM_MARK).append(' ').append(sweptBroke)
                .append(sweptBroke == 1 ? " step broke" : " steps broke")
                .append(" in this tool, so this run is incomplete whatever the rest of it says.");
        else if (judged.findings() == 0 && moved.moved() == 0 && moved.compared()
                 && judged.incomplete().isEmpty())
            said.append(SUCCESS_MARK).append(" Nothing outside its audience, and nothing moved —")
                .append(" every caller judged on every root.");
        else {
            // THE PLAIN STATE DOES THE EXPLAINING, because it is the one that will be on screen almost
            // every time. A bar with no badge and no reason reads as "ran, nothing to say", and the
            // whole point of the three states is that this one is NOT that.
            if (judged.findings() > 0)
                said.append(judged.findings())
                    .append(judged.findings() == 1 ? " standing finding" : " standing findings")
                    .append(" against the declaration, unchanged by this run.");
            else
                said.append("Nothing outside its audience.");
            if (!moved.compared())
                said.append("  Nothing was recorded for this host before, so this is a first census"
                            + " and not a comparison.");
            else if (moved.moved() > 0)
                said.append("  ").append(moved.moved())
                    .append(moved.moved() == 1 ? " pair moved" : " pairs moved")
                    .append(!newlyOpen.isEmpty() ? "."
                            : moved.moved() == 1 ? " — not into a finding."
                                                 : " — none of them into a finding.");
            if (!judged.incomplete().isEmpty())
                said.append("  Not a clean run: ")
                    .append(String.join("; ", judged.incomplete())).append('.');
        }
        return said.append("  ").append(tally).append('.').toString();
    }

    /**
     * The diff, with the five reported kinds first and a scoped caller's drift under its own heading.
     *
     * <p>Why the scoped drift is listed rather than counted: a signed-out count moving is traffic —
     * people are booking — but a SIGNED-IN caller's count is their own scope, so {@code Person|fo} going
     * from 1 to 49,667 is read enforcement lost wearing the same MOVED label as a booking arriving. It is
     * not judged, because calling it a finding needs a threshold and every one available today is
     * guessed; it is also not folded into a bracketed count, because that is how it would go out unseen.
     */
    private DiffTally showSweepDiff(boolean partial) {
        sweepDiff.getItems().clear();
        if (sweptHost == null) {
            sweepDiff.setPlaceholder(new Label("This run named no host, so there is no census to"
                                               + " compare it with."));
            return DiffTally.none();
        }
        java.util.Map<String, SweepCensus.Answer> recorded;
        try {
            recorded = new SweepCensus(Path.of("conf"), sweptHost).load();
        } catch (Exception e) {
            sweepDiff.setPlaceholder(new Label("The census for " + sweptHost + " could not be read: "
                                               + e.getMessage()));
            return DiffTally.none();
        }
        // A RECORD IS OFFERED EVEN AFTER A PARTIAL RUN, except where it would establish a first census:
        // record() merges, so a broken step keeps the answer already recorded rather than punching a
        // hole in it. recordSweep() makes that distinction, because it is the one that knows whether
        // anything was recorded before.
        sweepRecord.setDisable(sweptAnswers.isEmpty());
        if (recorded.isEmpty()) {
            sweepDiff.setPlaceholder(new Label("Nothing was recorded for " + sweptHost + " before, so"
                + " this run is a first census rather than a comparison. Record it, and the next run is"
                + " the one that can report movement."));
            sayCensusAge();
            return DiffTally.none();
        }
        List<SweepCensus.Difference> differences = SweepCensus.diff(recorded, sweptAnswers);
        List<SweepCensus.Difference> findings = differences.stream()
            .filter(d -> d.change().worthReporting()).toList();
        List<SweepCensus.Difference> drift = SweepCensus.scopedDrift(differences);
        List<SweepCensus.Difference> rest = SweepCensus.quietRest(differences);
        long unchanged = differences.stream()
            .filter(d -> d.change() == SweepCensus.Change.UNCHANGED).count();
        sweepDiff.getItems().addAll(findings);
        sweepDiff.getItems().addAll(drift);
        StringBuilder note = new StringBuilder();
        if (findings.isEmpty())
            note.append("Nothing moved — ").append(unchanged)
                .append(" root/caller pairs answered what they answered last time.");
        else
            note.append(findings.size()).append(findings.size() == 1 ? " finding" : " findings")
                .append(" — a root that changed what a caller can see at all.");
        if (!drift.isEmpty())
            note.append("  Below them, ").append(drift.size())
                .append(" signed-in caller's count changed: NOT judged, because that count is the"
                        + " caller's own scope and nothing here says what the slice should be.");
        if (!rest.isEmpty()) {
            java.util.Map<SweepCensus.Change, Long> byKind = new java.util.LinkedHashMap<>();
            for (SweepCensus.Difference difference : rest)
                byKind.merge(difference.change(), 1L, Long::sum);
            note.append("  (").append(byKind.entrySet().stream()
                    .map(e -> e.getValue() + " " + e.getKey().label())
                    .collect(java.util.stream.Collectors.joining(", ")))
                .append(" — not findings.)");
        }
        if (partial)
            note.append("  This diff is over a run that STOPPED, so a root it never reached is missing"
                        + " from it rather than unchanged.");
        sweepAgainst.setText(note.toString());
        sweepDiff.setPlaceholder(new Label("Nothing moved."));
        // THE WRONG WAY ONLY. worthReporting() is true of CLOSED and NARROWED too, and it is right to
        // SHOW those -- a root that shut is news. It is not right to go red over one: a badge that
        // reddens when a control starts working teaches the colour to mean "something changed", and
        // then the colour has nothing left to say when something breaks.
        java.util.Set<String> opened = findings.stream()
            .filter(d -> d.change() == SweepCensus.Change.OPENED
                         || d.change() == SweepCensus.Change.WIDENED)
            .map(SweepCensus.Difference::key)
            .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new));
        return new DiffTally(opened, findings.size(), true);
    }

    /**
     * This run against the DECLARATION — what is wrong, rather than what moved.
     *
     * <h3>Why it is a second list and not more rows in the diff</h3>
     *
     * <p>Because they answer different questions and one of them has no previous run in it. The diff
     * compares this run with the last recording, so a root that was wrongly open in November and is
     * wrongly open in December is UNCHANGED there — the instrument goes quiet on exactly the standing
     * faults. This compares the run with what somebody declared, which has no date on it and does not
     * get quieter the longer a fault stands.
     *
     * <h3>It reports and never fails</h3>
     *
     * <p>The same rule the terminal keeps: 82 standing violations turned into 82 red assertions would
     * make the tool permanently red, and a control that shouts about known state has no signal left for
     * new state. The one thing that IS a refusal — a class in the model with no row at all — is shown
     * as a finding here and is what makes {@code kbs sweep} exit 2.
     *
     * <p>Every verdict comes from {@code VisibilityDeclaration}, never from a rule restated here, for
     * the reason {@code VisibilityMark}'s javadoc gives: a window that judged one more tier than the
     * CLI would be a second opinion derived from the same file.
     */
    private DeclarationTally showSweepDeclaration(boolean partial) {
        sweepDeclared.getItems().clear();
        if (sweptAnswers.isEmpty()) {
            sweepDeclaredNote.setText("");
            sweepDeclared.setPlaceholder(new Label("This run recorded no answer, so there is nothing"
                                                   + " to judge against the declaration."));
            return DeclarationTally.none();
        }

        // THE SAME TWO COLLECTIONS KbsCli.sweep BUILDS, from the same answers. ABSENT is excluded from
        // both: the model naming a table the database does not have is neither an open root nor a
        // closed one, and counting it as a refusal would report a missing table as a control working.
        java.util.Map<String, SweptAnswer> anonymousAnswered = new java.util.LinkedHashMap<>();
        // Entity -> slot -> did it answer, kept per SLOT for the reason KbsCli.sweep keeps it that way:
        // with the arms confirmed the verdict is per caller, so a root declared `bo` answering `fo` is a
        // finding while the same root answering `bo` is not, and one boolean per entity cannot say which.
        java.util.Map<String, java.util.Map<String, SweptAnswer>> answeredByClient =
            new java.util.LinkedHashMap<>();
        java.util.Set<String> askedByAClient = new java.util.LinkedHashSet<>();
        // COUNTED BY TABLE, not by answer, because a table the model names and the database does not
        // have is ONE finding about the MODEL and the sweep asks about it once per caller. Counting
        // the answers reported two missing tables swept as four callers as "8 tables the model names
        // are not in the database", which is a number that exists nowhere.
        java.util.Set<String> absent = new java.util.LinkedHashSet<>();
        sweptAnswers.forEach((key, answer) -> {
            String probe = key.substring(0, Math.max(key.lastIndexOf('|'), 0));
            String entity = EntitySweep.entityOf(probe);
            if (entity == null)
                return;
            if (SweepCensus.ABSENT.equals(answer.outcome())) {
                absent.add(entity);
                return;
            }
            // Read off the PROBE's own name, the way the terminal reads it off probe().anonymous(),
            // rather than off the caller half of the key. The two agree today; only one of them is
            // what the CLI asks.
            if (probe.endsWith(EntitySweep.ANONYMOUS_SUFFIX)) {
                anonymousAnswered.put(entity, new SweptAnswer(key, answer.answered()));
                return;
            }
            askedByAClient.add(entity);
            answeredByClient.computeIfAbsent(entity, e -> new java.util.LinkedHashMap<>())
                            .put(SweepCensus.callerOf(key), new SweptAnswer(key, answer.answered()));
        });

        List<DeclaredLine> lines = new java.util.ArrayList<>();
        int allowed = 0, closed = 0, notJudged = 0;
        List<String> violations = new java.util.ArrayList<>();
        List<String> publicButRefused = new java.util.ArrayList<>();
        java.util.Set<String> findingKeys = new java.util.LinkedHashSet<>();
        for (java.util.Map.Entry<String, SweptAnswer> swept : anonymousAnswered.entrySet()) {
            String name = swept.getKey();
            String declared = "declared "
                + declarationAudience(name) + ", ";
            switch (declaration.verdictFor(name, swept.getValue().answered())) {
                case VIOLATES -> {
                    violations.add(name + " — " + declared + "answered a caller with no session");
                    findingKeys.add(swept.getValue().key());
                }
                case ALLOWED -> allowed++;
                case CLOSED -> closed++;
                // The opposite finding from CLOSED and NOT a control working: a root the declaration
                // says is public, refused, is a public booking page that has lost its read.
                case REFUSED_THOUGH_PUBLIC -> {
                    publicButRefused.add(name + " — declared public, and the server refused a visitor");
                    findingKeys.add(swept.getValue().key());
                }
                case NOT_JUDGED -> notJudged++;
                case UNDECLARED -> { }   // listed on its own below, which is the refusal
            }
        }

        // ONE LINE PER (root, slot) THAT IS A FINDING, the same shape the terminal prints: with an arm
        // the verdict belongs to the pair and not to the root.
        List<String> servedToAClient = new java.util.ArrayList<>();
        List<String> refusedThoughPermitted = new java.util.ArrayList<>();
        int closedToClients = 0, allowedToClients = 0;
        java.util.Set<String> slotsWithNoArm = new java.util.LinkedHashSet<>();
        for (String name : askedByAClient) {
            java.util.Map<String, SweptAnswer> bySlot =
                answeredByClient.getOrDefault(name, java.util.Map.of());
            for (java.util.Map.Entry<String, SweptAnswer> slot : bySlot.entrySet()) {
                VisibilityDeclaration.Arm arm = sweptArms.get(slot.getKey());
                if (arm == null)
                    slotsWithNoArm.add(slot.getKey());
                String who = slot.getKey() + (arm == null ? "" : " (" + arm.code() + ")");
                switch (declaration.clientVerdictFor(name, slot.getValue().answered(), arm)) {
                    case SERVED_TO_A_CLIENT -> {
                        servedToAClient.add(name + " — declared " + declarationAudience(name)
                                            + ", which " + who + " is outside, and it answered");
                        findingKeys.add(slot.getValue().key());
                    }
                    case REFUSED_THOUGH_PERMITTED -> {
                        refusedThoughPermitted.add(name + " — declared " + declarationAudience(name)
                                                   + ", which " + who + " is inside, and it REFUSED");
                        findingKeys.add(slot.getValue().key());
                    }
                    case CLOSED_TO_CLIENTS -> closedToClients++;
                    case ALLOWED_TO_A_CLIENT -> allowedToClients++;
                    default -> { }
                }
            }
        }
        // THE THIRD STATE. A root in the judged tier that this census holds no signed-in answer for --
        // the step was skipped, broke, or was never run -- is neither open nor shut, and used to fall
        // out of both tallies with nothing naming it. Only asked when the signed-in half was swept at
        // all; otherwise every root in the tier is "silent" and the sentence says nothing.
        List<String> silentToClients = new java.util.ArrayList<>();
        if (!askedByAClient.isEmpty())
            for (String name : sweptEntities)
                if (!askedByAClient.contains(name)
                    && (declaration.judgesClients(name)
                        || sweptArms.values().stream()
                                    .anyMatch(arm -> declaration.judgesClients(name, arm))))
                    silentToClients.add(name);

        // EACH HALF IS REPORTED ONLY IF IT WAS SWEPT. The sections used to be added whatever the run
        // held, so a --signed-in-only census printed "0 root(s) answered a caller with no session" --
        // true of a question nobody asked, and indistinguishable on screen from a clean result.
        if (anonymousAnswered.isEmpty())
            lines.add(new DeclaredLine("the signed-out caller was not swept, so nothing here judges"
                                       + " what a caller with no session reads", false, false));
        else {
            addDeclaredSection(lines, violations.size() + " root(s) answered a caller with no session"
                               + " that the declaration says should not", violations);
            addDeclaredSection(lines, publicButRefused.size() + " root(s) declared public that the"
                               + " server REFUSED — the public pages reading them do not work",
                               publicButRefused);
        }
        if (askedByAClient.isEmpty())
            lines.add(new DeclaredLine("no signed-in caller was swept, so nothing here judges what a"
                                       + " client reads", false, false));
        else {
            addDeclaredSection(lines, servedToAClient.size() + " root/caller pair(s) answered a caller"
                               + " the declaration puts OUTSIDE the root's audience", servedToAClient);
            if (!refusedThoughPermitted.isEmpty())
                addDeclaredSection(lines, refusedThoughPermitted.size() + " root/caller pair(s) REFUSED"
                                   + " a caller the declaration puts inside the root's audience",
                                   refusedThoughPermitted);
            if (!silentToClients.isEmpty())
                addDeclaredSection(lines, silentToClients.size() + " root(s) the declaration judges"
                                   + " were neither answered nor refused by any signed-in caller, so"
                                   + " they are judged neither way", silentToClients);
        }

        // THE ONE REFUSAL, and it is last because it is the shortest list and must not be scrolled
        // past. A class in the model with no row is not a wrong judgement, it is no judgement.
        java.util.Set<String> undeclared = declaration.undeclared(sweptEntities);
        addDeclaredSection(lines, undeclared.size() + " class(es) in the model have NO ROW in the"
                           + " declaration, so nobody has said what may read them",
                           List.copyOf(undeclared));

        sweepDeclared.getItems().addAll(lines);
        StringBuilder said = new StringBuilder();
        if (!anonymousAnswered.isEmpty())
            said.append(allowed).append(" declared public and answered, ").append(closed)
                .append(" declared narrower and refused, ").append(notJudged)
                .append(" governed by their own rule and not judged here.");
        if (!askedByAClient.isEmpty())
            said.append(said.length() == 0 ? "" : "  ").append(allowedToClients)
                .append(" pair(s) answered a caller that may read the root, ").append(closedToClients)
                .append(" refused one that may not")
                .append(sweptArms.isEmpty()
                        ? " — NO ARM was recorded for any slot, so only `none` and `server` were"
                          + " judged."
                        : ".");
        said.append("  A count of zero is still an answer: on an anonymised copy an empty table reads"
                    + " the same as a closed root, and is not one.");
        if (partial)
            said.append("  This run STOPPED, so a root it never reached is missing from this rather"
                        + " than clean.");
        sweepDeclaredNote.setText(said.toString());

        // WHY THIS RUN CANNOT BE CALLED CLEAN, in the operator's words rather than as a flag. Each of
        // these is a way for a run to find nothing because it did not look, which is the one thing a
        // green bar must never mean -- Theme.successBackground states the rule and this is where it
        // bites: the absence of a finding is also what an unasked question looks like.
        List<String> incomplete = new java.util.ArrayList<>();
        if (partial)
            incomplete.add("the run stopped part way");
        if (sweptBroke > 0)
            incomplete.add(sweptBroke + (sweptBroke == 1 ? " step" : " steps") + " broke in this tool");
        if (anonymousAnswered.isEmpty())
            incomplete.add("the signed-out caller was not swept");
        if (askedByAClient.isEmpty())
            incomplete.add("no signed-in caller was swept");
        else if (!slotsWithNoArm.isEmpty())
            incomplete.add("no arm was recorded for " + String.join(", ", slotsWithNoArm)
                           + ", so only `none` and `server` were judged for "
                           + (slotsWithNoArm.size() == 1 ? "it" : "them"));
        if (!absent.isEmpty())
            incomplete.add(absent.size() + (absent.size() == 1 ? " table the model names is"
                           : " tables the model names are") + " not in the database");
        if (!silentToClients.isEmpty())
            incomplete.add(silentToClients.size() + " root(s) the declaration judges were neither"
                           + " answered nor refused");

        // NO PLACEHOLDER IS SET HERE. addDeclaredSection emits a line even for an empty section and
        // the undeclared section is unconditional, so this list is never empty past this point -- a
        // placeholder set here could only ever be dead text claiming the declaration found nothing.
        // The one reachable placeholder is the early return above, for a run that recorded no answer.
        return new DeclarationTally(findingKeys,
                                    violations.size() + publicButRefused.size()
                                    + servedToAClient.size() + refusedThoughPermitted.size(),
                                    undeclared.size(), List.copyOf(incomplete));
    }

    /** A heading and its findings, or a single quiet line when there are none. */
    private static void addDeclaredSection(List<DeclaredLine> lines, String heading,
                                           List<String> findings) {
        if (findings.isEmpty()) {
            // SAID RATHER THAN OMITTED. A section that disappears when it is clean teaches the eye
            // that whatever is on screen is everything there is to check -- and an empty list and a
            // list that was never computed look identical.
            lines.add(new DeclaredLine("0 " + heading.substring(heading.indexOf(' ') + 1),
                                       false, false));
            return;
        }
        lines.add(new DeclaredLine(heading, true, false));
        for (String finding : findings)
            lines.add(new DeclaredLine("    " + finding, false, true));
    }

    /** One root's declared audience, in the file's own words, or a word for having no row at all. */
    private String declarationAudience(String entity) {
        return audienceOf(declaration, entity);
    }

    /** The same, for the static row builder: one wording for the audience, in one place. */
    private static String audienceOf(VisibilityDeclaration declaration, String entity) {
        VisibilityDeclaration.Entry entry = declaration.entryFor(entity);
        return entry == null ? "nothing" : entry.read().name().toLowerCase().replace('_', '-');
    }

    /**
     * A {@link javafx.scene.paint.Color} as the hex a JavaFX stylesheet takes.
     *
     * <p>Needed because the marks are {@code Color} and the list cells are styled with CSS strings.
     * Rounded rather than truncated: {@code (int) (0.996 * 255)} is 253, which is a different red.
     */
    private static String cssOf(javafx.scene.paint.Color color) {
        return String.format("#%02X%02X%02X",
                             (int) Math.round(color.getRed() * 255),
                             (int) Math.round(color.getGreen() * 255),
                             (int) Math.round(color.getBlue() * 255));
    }

    /**
     * Writes this run into the census — unless it would establish a FIRST one with holes in it.
     *
     * <p>That exception is the whole reason this is not a one-line handler. A later run that breaks on a
     * step keeps the recorded answer, because {@code record()} merges, so the hole is temporary. A FIRST
     * census has nothing to merge with: the steps that broke are simply absent, and they come back as
     * {@code NEW} on the next run — which is deliberately not a finding. A root that was wide open would
     * then read as a clean run for as long as nobody re-recorded.
     */
    private void recordSweep() {
        // WHICH CENSUS. The two sweeps share this button and write different files; a button that
        // recorded "the last run" by looking at whichever set of answers was non-empty would, after a
        // fields run that found nothing, write the PREVIOUS classes run into the entity census under
        // today's date. The flag is set when a run starts, so it names the press rather than the files.
        switch (lastRun) {
            case FIELDS -> recordFieldSweep();
            case BOTH -> recordBothSweeps();
            default -> recordClassesSweep();
        }
    }

    /**
     * Writes both censuses, because a "Run both" press owns both and recording half of it silently is
     * the failure this button already has a comment about.
     *
     * <p>Each recorder either writes a sentence or returns having touched nothing — a host that never
     * answered, a run with no rows. Blanking the line first is what turns "did it write?" into "is it
     * empty?", which is the whole reason for doing it that way rather than comparing against whatever
     * the line happened to hold. Both sentences are kept: one of them can be a refusal (a first census
     * from an incomplete run) while the other is a clean write, and that pair is the honest report.
     */
    private void recordBothSweeps() {
        sweepAgainst.setText("");
        recordClassesSweep();
        String classes = sweepAgainst.getText();
        sweepAgainst.setText("");
        recordFieldSweep();
        String fields = sweepAgainst.getText();
        sweepAgainst.setText(java.util.stream.Stream.of(classes, fields)
            .filter(said -> said != null && !said.isEmpty())
            .collect(java.util.stream.Collectors.joining("  ")));
    }

    private void recordClassesSweep() {
        if (sweptHost == null || sweptAnswers.isEmpty())
            return;
        try {
            SweepCensus census = new SweepCensus(Path.of("conf"), sweptHost);
            boolean first = census.load().isEmpty();
            int missing = sweptPlanned - sweptAnswers.size();
            if (first && missing > 0) {
                sweepAgainst.setText("✖ This run answered " + sweptAnswers.size() + " of "
                    + sweptPlanned + " steps, so it cannot be the first census for " + sweptHost + ": "
                    + missing + " root/caller pair(s) are missing"
                    + (sweptBroke > 0 ? " (" + sweptBroke + " broke)" : "")
                    + ", and a missing answer comes back as 'new' rather than as a finding — so a root"
                    + " that opened would read as a clean run. Nothing was written. Sweep again.");
                return;
            }
            List<String> forgotten = census.record(sweptAnswers, sweptEntities, sweptArmCodes);
            StringBuilder said = new StringBuilder("Recorded " + sweptAnswers.size()
                + " answers as the new census for " + sweptHost + ".");
            if (first)
                said.append(" Nothing was recorded here before, so this is the census the NEXT run is"
                            + " judged against rather than a comparison.");
            if (!forgotten.isEmpty())
                said.append(" Forgot ").append(forgotten.size())
                    .append(" answer(s) for roots the model no longer has.");
            sweepAgainst.setText(said.toString());
            sweepRecord.setDisable(true);
            // The Domain panel reads the same file, and it has just changed. Without this its column
            // keeps the pre-run numbers until the host is switched and switched back.
            censusHost = null;
            refreshCensus();
        } catch (Exception e) {
            sweepAgainst.setText("✖ Nothing was written: " + e.getMessage());
        }
    }


    // ---- The fields sweep, beside the classes one -------------------------------------------------

    /**
     * Which of the two sweeps last produced what is on screen, so one Record button cannot write a run
     * into the other's census.
     *
     * <p>Two buttons would have been the other answer and it is worse: the panel already carries two Run
     * buttons, and a third and fourth button whose difference is which file they write to is a row of
     * controls where the dangerous one is distinguished by its label alone. One button that knows what
     * ran is checkable, and {@code WindowLayoutCheck} checks it.
     */
    /**
     * Which sweep's answers are current, and therefore which census Record writes.
     *
     * <p>{@code BOTH} is the state the comment on {@code recordSweep} used to say could not exist —
     * and could not, until one press could start both. It is not a third kind of run: it says that two
     * runs of this press are each the newest of their own kind, so Record owes both files.
     */
    private enum LastRun { NONE, CLASSES, FIELDS, BOTH }

    private LastRun lastRun = LastRun.NONE;

    private final Button fieldsRun = new Button("Run fields sweep");

    /**
     * Whether to ask a caller outside staff about the staff-only columns — OFF, and deliberately.
     *
     * <p>That rule is a tripwire: enforced on staging, only WATCHED on production, where every non-staff
     * read of one adds to the running total somebody is waiting to see stay at zero before enforcing it.
     * A tick box that was on by default would make the window spend that evidence the first time anybody
     * pressed Run against production, and the person pressing it would have no way to know.
     */
    private final CheckBox fieldsStaffOnly =
        new CheckBox("Fields sweep: ask the staff-only columns too (not on production)");

    private FieldSweepRunner.Result fieldResult;
    private String fieldHost;
    private java.util.Set<String> fieldEntities = java.util.Set.of();

    /**
     * The other census: every COLUMN of every class this caller can read, against what the build
     * declares about columns.
     *
     * <h3>Why this one can assert where the classes sweep cannot</h3>
     *
     * <p>No declaration says what each tier must COUNT, so the classes sweep compares and never asserts.
     * For columns the declaration is complete — {@code ColumnRules} names every column that is refused
     * and to whom — so a column refused that nothing denies, or read that something denies, is a finding
     * on the FIRST run, with no census at all.
     *
     * <h3>What it does not ask</h3>
     *
     * <p>The nine watched columns, ever: a watch is not a protection, each read is logged with a running
     * total, and that total is the evidence a deny is decided on. And the ten staff-only ones unless the
     * box above is ticked. Both are listed in the panel after the run, so "not asked" is never silent.
     */
    private void runFieldSweep() {
        if (scenarioRunning || sweepRunning) {
            sweepProgress.setText("✖ Another run is in flight. One at a time: both sign in on the"
                                  + " same connection.");
            return;
        }
        List<DomainModelDescription.ColumnOfClass> model =
            DomainModelDescription.columnsOf(KbsDataSource.ID);
        if (model.isEmpty()) {
            sweepProgress.setText("✖ The domain model is not loaded, so this would ask about no column"
                                  + " at all and report it clean.");
            return;
        }
        List<String> slots = sweepSignedIn.isSelected() ? sweepSlots() : List.of();
        boolean withAnonymous = sweepAnonymous.isSelected();
        ServerEndpoint asked = windowServer();
        String missing = FieldSweepRunner.missingPreconditions(slots, Path.of("conf"), asked,
            withAnonymous, System.currentTimeMillis());
        if (missing != null) {
            sweepProgress.setText("✖ " + missing);
            return;
        }
        java.util.Set<String> entities = new java.util.LinkedHashSet<>();
        for (DomainModelDescription.ColumnOfClass column : model)
            entities.add(column.entity());
        fieldHost = censusHostLabel(slots, asked);
        fieldEntities = java.util.Set.copyOf(entities);
        fieldResult = null;
        lastRun = LastRun.FIELDS;

        // THE ENTITY CENSUS NARROWS THIS ONE: where the tier refuses the root, every column of it is
        // refused for the root's reason, so asking there re-measures the classes sweep one statement at
        // a time. With nothing recorded, every class is asked — right, slower, and said below.
        java.util.Map<String, java.util.Set<String>> readable;
        try {
            readable = FieldSweepRunner.readableFrom(
                new SweepCensus(Path.of("conf"), fieldHost).load());
        } catch (Exception unreadable) {
            readable = java.util.Map.of();
        }
        boolean askStaffOnly = fieldsStaffOnly.isSelected();
        int planned = 0;
        for (List<FieldSweep.Step> steps
             : FieldSweep.plan(model, readable.get(FieldCensus.NOBODY), false, askStaffOnly).values())
            planned += steps.size();
        planned *= Math.max(1, (withAnonymous ? 1 : 0) + slots.size());

        sweepRunning = true;
        setBusy(true);
        syncRerun();
        takeRunMutex(true);
        sweepRun.setDisable(true);
        fieldsRun.setDisable(true);
        sweepBoth.setDisable(true);
        sweepRecord.setDisable(true);
        // Cleared before the run, like the classes sweep: what is on screen must never be a mixture of
        // this run's rows and the last one's.
        sweepDiff.getItems().clear();
        sweepDeclared.getItems().clear();
        sweepDeclaredNote.setText("");
        sweptAnswers.clear();
        sweepBar.setProgress(0);
        showSweepBar(true);

        ResultView view = targetView(false);
        view.statement = "fields — every column of every class, asked as "
            + (withAnonymous ? "the signed-out caller" + (slots.isEmpty() ? "" : " and ") : "")
            + String.join(", ", slots) + "\n\n" + askedOn(fieldHost, null)
            + "\n\nEvery statement is `where id = -1`: nothing it sends can return a row.";
        view.statementIsExecutable = false;
        view.origin = ResultOrigin.NONE;
        view.originLive = false;
        view.showStatement(showStatement.isSelected());
        running(view, "fields", "running…", "Asking every column in the model…");

        List<String[]> rows = new java.util.ArrayList<>();
        int[] sent = {0};
        int total = planned;
        java.util.Map<String, java.util.Set<String>> canRead = readable;
        long timeout = timeoutMillis;
        // The window's own clock rather than FieldSweepRunner.Result.millis(), which measures the same
        // span to within a thread start -- so that the two legs' times come from ONE definition of when
        // a run begins, and so that a leg which refused, and therefore has no Result at all, still says
        // how long it spent finding that out.
        long began = System.currentTimeMillis();
        Thread worker = new Thread(() -> {
            String failure = null;
            FieldSweepRunner.Result result = null;
            try {
                result = FieldSweepRunner.run(model, canRead, slots, withAnonymous, askStaffOnly,
                    Path.of("conf"), asked, KbsDataSource.ID, timeout,
                    endpoint -> KbsCliUiVariablesResolver.connect(endpoint, timeout),
                    (caller, step, answer, note, millis) -> {
                        int done = ++sent[0];
                        Platform.runLater(() -> fieldCounted(done, total));
                    });
            } catch (Exception e) {
                failure = String.valueOf(e.getMessage());
            }
            String refusal = failure;
            FieldSweepRunner.Result finished = result;
            long took = System.currentTimeMillis() - began;
            Platform.runLater(() -> finishFieldSweep(view, rows, finished, refusal, took));
        });
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * The count-down for a fields run, which can pass its own total and says so rather than clamping.
     *
     * <p>A refused batch is asked again in halves, so the planned number is a FLOOR and not a target.
     * The sentence under the bar has always said so — "337 of 235 statements — the extra ones are
     * narrowing a refused batch" — but the BAR used to clamp to full and sit there, which is the one
     * state a progress bar cannot describe: full-and-still-going is pixel for pixel a run that has
     * finished. The sentence said "going", the bar said "done", and the bar is what gets looked at.
     *
     * <p>So past the planned total it goes INDETERMINATE. That is not a worse bar, it is the honest one:
     * from the first narrowing ask onwards the denominator is known to be wrong, no fraction over it
     * means anything, and "still working, and how much is left cannot be known" is precisely what an
     * indeterminate bar says. A guest run is where this shows — the guest tier refuses most of what it
     * is asked, every refused batch is re-asked in halves, and 235 planned statements become 337.
     *
     * <p>The switch is at {@code done > total}, not at {@code done == total}: a run that lands exactly
     * on its planned total has genuinely finished, and ending on an indeterminate flicker would be the
     * same lie pointing the other way. Nothing has to put the bar back, because every ending calls
     * {@link #showSweepBar(boolean)} with false, and that sets the fraction to zero — which is also
     * what makes it determinate again for the classes sweep, whose denominator is exact.
     */
    private void fieldCounted(int done, int total) {
        sweepBar.setProgress(total <= 0 ? 0
            : done <= total ? done / (double) total
            : javafx.scene.control.ProgressIndicator.INDETERMINATE_PROGRESS);
        sweepProgress.setText(done + " of " + total + " statements"
            + (done > total ? " — the extra ones are narrowing a refused batch" : ""));
    }

    /** Shows the run, the verdict against the column rules, and the diff against this host's census. */
    private void finishFieldSweep(ResultView view, List<String[]> rows,
                                  FieldSweepRunner.Result result, String refusal,
                                  long elapsedMillis) {
        fieldResult = result;
        results.getSelectionModel().select(view.tab);
        if (result != null)
            for (FieldSweepRunner.Measured measured : result.measured())
                rows.add(new String[]{
                    String.valueOf(measured.column()), measured.caller(),
                    measured.actual().name().toLowerCase()
                        + (measured.note() == null ? "" : ": " + measured.note()),
                    fieldVerdictOf(measured)});
        view.showRows();
        // The same line, in the same words, for the same reason -- see askedOn. A leg that REFUSED gets
        // it too: four minutes before a refusal is a timeout and 200 ms is a closed door, and the tab
        // says the same word for both.
        view.statement = view.statement.replace(askedOn(fieldHost, null),
                                                askedOn(fieldHost, elapsedLabel(elapsedMillis)));
        view.showStatement(showStatement.isSelected());
        if (result == null) {
            view.clearRows();
            settled(view, "fields", "refused");
            describe(view, PROBLEM_MARK + " " + (refusal == null ? "nothing ran" : refusal));
        } else {
            String tally = result.measured().size() + " column/caller pairs in "
                + result.statements() + " statements (" + result.narrowed() + " narrowing), "
                + result.absentFromDatabase().size() + " absent from the database, "
                + result.brokeInTheTool() + " broke";
            show(view, new Result(FIELD_COLUMNS, rows, tally, FIELD_VERDICT_COLUMN));
            settled(view, "fields", tally);
            describe(view, fieldVerdict(result, refusal));
        }
        showFieldLines(result, refusal);
        showSweepBar(false);
        sweepRunning = false;
        setBusy(false);
        syncRerun();
        takeRunMutex(false);
    }

    static final String[] FIELD_COLUMNS = {"column", "caller", "answer", "against the rules"};

    static final int FIELD_VERDICT_COLUMN = List.of(FIELD_COLUMNS).indexOf("against the rules");

    /**
     * One measured column's verdict, in the words the cell colours itself from.
     *
     * <p>A staff-only column asked by a caller outside staff is never a verdict: its rule is enforced on
     * staging and only watched on production, so BOTH answers are correct somewhere. What it gets is a
     * reading of which of the two this server is.
     */
    static String fieldVerdictOf(FieldSweepRunner.Measured measured) {
        if (measured.actual() == FieldSweep.Answer.BROKE)
            return UNJUDGED_MARK + " the statement did not run, so nothing was measured";
        if (measured.expected() == FieldSweep.Expectation.EITHER)
            return UNJUDGED_MARK + " staff-only here: "
                   + (measured.actual() == FieldSweep.Answer.REFUSED
                      ? "this server enforces that rule" : "this server only WATCHES that rule");
        if (measured.isFinding())
            return PROBLEM_MARK + " " + measured.finding();
        return SUCCESS_MARK + (measured.expected() == FieldSweep.Expectation.SHUT
                               ? " refused, as this build declares"
                               : " read, and nothing declares otherwise");
    }

    /** What a finished fields run amounts to, and therefore what colour the line is. */
    String fieldVerdict(FieldSweepRunner.Result result, String refusal) {
        if (refusal != null)
            return PROBLEM_MARK + " The run stopped: " + refusal
                   + " — what is below is part of a run, not a result.";
        // ADDED, NOT CHOSEN BETWEEN. A run can break AND find something, and the worst outcome is the
        // one where the break is the reason the finding looks the way it does. The headline keeps the
        // order that matters to a reader -- findings, then the model, then the tool -- and the
        // incompleteness is said on the end of whichever one it is, rather than losing to it.
        String incomplete = result.brokeInTheTool() == 0 ? ""
            : "  " + result.brokeInTheTool() + " statement(s) broke in this tool, so this run is"
              + " incomplete whatever the rest of it says.";
        int findings = result.findings().size();
        if (findings > 0)
            return PROBLEM_MARK + " " + findings + (findings == 1 ? " column is" : " columns are")
                   + " not what this build declares: " + result.findings().stream()
                       .map(m -> String.valueOf(m.column())).distinct().limit(4)
                       .collect(java.util.stream.Collectors.joining(", "))
                   + (findings > 4 ? ", …" : "") + "." + incomplete;
        if (!result.absentFromDatabase().isEmpty())
            return PROBLEM_MARK + " The model names " + result.absentFromDatabase().size()
                   + " column(s) the database does not have, so any DQL naming one fails at Postgres: "
                   + result.absentFromDatabase().stream().map(m -> String.valueOf(m.column()))
                       .distinct().limit(4).collect(java.util.stream.Collectors.joining(", ")) + "."
                   + incomplete;
        if (result.brokeInTheTool() > 0)
            return PROBLEM_MARK + " " + result.brokeInTheTool() + " statement(s) broke in this tool,"
                   + " so this run is incomplete whatever the rest of it says.";
        return SUCCESS_MARK + " Every column answered or was refused as this build declares — "
               + result.measured().size() + " column/caller pairs, " + result.notAsked().size()
               + " left out on purpose.";
    }

    /**
     * The lower half of the panel after a fields run: what moved, what was read about the tripwire, and
     * what was deliberately not asked.
     *
     * <p>In {@code sweepDeclared} rather than in {@code sweepDiff}, which is typed to the classes
     * sweep's own difference. The list takes a line and a severity, which is all three of these are.
     */
    private void showFieldLines(FieldSweepRunner.Result result, String refusal) {
        sweepDiff.setPlaceholder(new Label("A fields sweep reports below rather than here: its"
                                           + " comparison is per column."));
        if (result == null) {
            sweepDeclaredNote.setText("Nothing ran, so there is nothing to compare.");
            sweepAgainst.setText(refusal == null ? "" : "✖ " + refusal);
            return;
        }
        List<DeclaredLine> lines = new java.util.ArrayList<>();
        FieldCensus census = new FieldCensus(Path.of("conf"), fieldHost);
        java.util.Map<String, FieldCensus.Recorded> recorded;
        java.util.Map<String, Boolean> staffWas;
        try {
            recorded = census.load();
            staffWas = census.staffnessOf();
        } catch (Exception unreadable) {
            recorded = java.util.Map.of();
            staffWas = java.util.Map.of();
        }
        List<FieldCensus.Difference> differences =
            FieldCensus.diff(recorded, result.census(), staffWas, result.staffness());
        List<FieldCensus.Difference> moved = differences.stream()
            .filter(d -> d.change().worthReporting()).toList();
        if (recorded.isEmpty())
            sweepAgainst.setText("Nothing recorded for "
                + (fieldHost == null ? "this host" : fieldHost) + " yet, so nothing is compared. The"
                + " verdict above stands on its own: unlike the classes sweep, this one does not need a"
                + " census to judge.");
        else {
            sweepAgainst.setText(moved.isEmpty()
                ? "Nothing moved since " + census.file().getFileName() + "."
                : moved.size() + (moved.size() == 1 ? " column changed" : " columns changed")
                  + " what a caller can read since " + census.file().getFileName() + ".");
            lines.add(new DeclaredLine("Against " + census.file().getFileName() + ":", true, false));
            if (moved.isEmpty())
                lines.add(new DeclaredLine("  nothing moved.", false, false));
            for (FieldCensus.Difference difference : moved)
                lines.add(new DeclaredLine("  " + difference.describe(), false, true));
        }
        List<String> readings = result.enforcementReads();
        if (!readings.isEmpty()) {
            lines.add(new DeclaredLine("What the staff-only columns say about this server:", true,
                                       false));
            for (String reading : readings)
                lines.add(new DeclaredLine("  " + reading, false, false));
        }
        if (!result.absentFromDatabase().isEmpty()) {
            lines.add(new DeclaredLine("The model names these and the database does not have them —"
                + " any DQL naming one fails at Postgres:", true, false));
            for (FieldSweepRunner.Measured absent : result.absentFromDatabase())
                lines.add(new DeclaredLine("  " + absent.column() + " (" + absent.column().key()
                                           + ") — " + absent.note(), false, true));
        }
        if (!result.notes().isEmpty()) {
            lines.add(new DeclaredLine("Refused, and not a finding:", true, false));
            for (String note : result.notes())
                lines.add(new DeclaredLine("  " + note, false, false));
        }
        if (!result.notAsked().isEmpty()) {
            lines.add(new DeclaredLine("Not asked, deliberately — " + result.notAsked().size()
                                       + " column(s):", true, false));
            for (FieldSweep.Skipped skipped : result.notAsked())
                lines.add(new DeclaredLine("  " + skipped.describe(), false, false));
        }
        // SAID OUT LOUD, like the exclusions above it: the key shape is a promise about columns this
        // run never named, and a promise nobody is shown cannot be checked against what it claims.
        long foreignKeys = result.measured().stream()
            .filter(each -> each.column().isForeignKey()).map(each -> each.column().toString())
            .distinct().count();
        if (foreignKeys > 0) {
            lines.add(new DeclaredLine("How the foreign keys were asked:", true, false));
            lines.add(new DeclaredLine("  " + FieldSweep.foreignKeyShapeNote((int) foreignKeys),
                                       false, false));
        }
        sweepDeclared.getItems().setAll(lines);
        sweepDeclaredNote.setText("A fields sweep judges itself against the column rules this build"
            + " carries, so it has a verdict on its first run. The census below adds what CHANGED.");
        // Offered even after a partial run, for the reason the classes sweep gives: record() merges, so
        // a broken statement keeps the answer already recorded rather than punching a hole in it. A run
        // that broke cannot establish a FIRST census, and recordFieldSweep is what knows that.
        sweepRecord.setDisable(result.census().isEmpty());
    }

    /** Writes this fields run into the host's column census. */
    private void recordFieldSweep() {
        if (fieldResult == null || fieldHost == null || fieldResult.census().isEmpty())
            return;
        try {
            FieldCensus census = new FieldCensus(Path.of("conf"), fieldHost);
            boolean first = census.load().isEmpty();
            if (first && fieldResult.brokeInTheTool() > 0) {
                sweepAgainst.setText("✖ " + fieldResult.brokeInTheTool() + " statement(s) broke in"
                    + " this tool, so this run"
                    + " cannot be the first census for " + fieldHost + ": the answers it is missing"
                    + " would come back as 'new' rather than as findings. Nothing was written.");
                return;
            }
            List<String> forgotten =
                census.record(fieldResult.census(), fieldEntities, fieldResult.staffness());
            StringBuilder said = new StringBuilder("Recorded " + fieldResult.census().size()
                + " class/caller row(s) as the column census for " + fieldHost + ".");
            if (first)
                said.append(" Nothing was recorded here before, so this is what the NEXT run is"
                            + " compared with.");
            if (!forgotten.isEmpty())
                said.append(" Forgot ").append(forgotten.size())
                    .append(" row(s) for classes the model no longer has.");
            sweepAgainst.setText(said.toString());
            sweepRecord.setDisable(true);
        } catch (Exception e) {
            sweepAgainst.setText("✖ Nothing was written: " + e.getMessage());
        }
    }

    /** The spread of dates in a census, for a line that must not present one date for many runs. */
    private String spreadOf(java.util.Map<String, SweepCensus.Answer> answers) {
        long oldest = Long.MAX_VALUE, newest = 0;
        for (SweepCensus.Answer answer : answers.values()) {
            long at = answer.recordedAtMillis();
            if (at <= 0)
                continue;
            oldest = Math.min(oldest, at);
            newest = Math.max(newest, at);
        }
        if (newest == 0)
            return "none of them carrying a date";
        return oldest == newest || age(oldest).equals(age(newest))
               ? "all " + age(newest) : "from " + age(oldest) + " to " + age(newest);
    }

    private static final String[] SCENARIO_COLUMNS =
        {"probe", "caller", "status", "count", "ms", "verdicts"};

    /**
     * What a scenario run amounts to — the thing a table of nine rows does not say.
     *
     * <h3>Why "nothing judged" is as loud as a violation</h3>
     *
     * <p>Not a style choice; it is the rule {@link Invariant.Verdict#describe} already sets, which
     * prints {@code ??} as loudly as {@code FAIL} because "a rehearsal that quietly evaluated nothing
     * and exited zero is exactly the shape of instrument this arc has already been misled by once". A
     * window reporting nine green steps over nine invariants that all declined to judge would be that
     * instrument again, in a nicer font.
     *
     * <p>The words are about the INVARIANTS, not about the project. "held" and "violated" say what the
     * comparisons did; whether that is good news depends on the scenario, and each scenario's own
     * summary — on the strip above the result — is where that is said. A violation in
     * {@code in-progress} is work not finished; the same violation in {@code enforced} is a control
     * that has slipped.
     */
    private static final class Tally {

        private int held, violated, notEvaluated, notApplicable, failed;

        void add(ScenarioRunner.Outcome outcome) {
            // A step that BROKE carries no verdicts, so held/violated/notEvaluated would all stay as they
            // were and a run where most steps threw still reported "✓ N held" in green.
            if (outcome.status() == ScenarioRunner.Status.FAILED)
                failed++;
            for (Invariant.Verdict verdict : outcome.verdicts())
                switch (verdict.outcome()) {
                    case HOLDS -> held++;
                    case VIOLATED -> violated++;
                    case NOT_EVALUATED -> notEvaluated++;
                }
        }

        /**
         * One more step the catalogue never applies to this caller.
         *
         * <p>Counted rather than shown, and counted rather than dropped. The table leaves these out
         * because they are the same four rows every run and reading past them is how somebody learns
         * to read past the skips that matter; the count stays because "9 steps" turning into "5 steps"
         * with nothing to say where the other four went is the kind of quiet subtraction this arc is
         * supposed to be an instrument against.
         */
        void addNotApplicable() {
            notApplicable++;
        }

        /** For a row count, when there is anything to add to it. */
        String notApplicableSuffix() {
            return notApplicable == 0 ? "" : " (+" + notApplicable + " n/a)";
        }

        private boolean judgedNothing() {
            return held == 0 && violated == 0;
        }

        /** Short enough for a tab. */
        String title() {
            if (violated > 0)
                return violated + " violated";
            if (failed > 0)
                return failed + " broke";
            return judgedNothing() ? "nothing judged" : held + " held";
        }

        /**
         * The whole count for the status bar, marked as a problem when it is one.
         *
         * <p>The mark is what turns the bar red, so it goes on a violation AND on a run that judged
         * nothing — the second being the one somebody would otherwise read as a pass.
         */
        String line(String scenario, int steps) {
            String counts = steps + " step" + (steps == 1 ? "" : "s") + " · " + scenario
                            + " · " + held + " held, " + violated + " violated, "
                            + notEvaluated + " not evaluated"
                            + (notApplicable == 0 ? ""
                               : " · " + notApplicable + " not applicable to this caller's arm")
                            + (failed == 0 ? "" : " · " + failed + " broke");
            if (violated > 0)
                return PROBLEM_MARK + " " + counts;
            if (failed > 0)
                return PROBLEM_MARK + " " + counts + " · " + failed + " step"
                       + (failed == 1 ? "" : "s") + " broke in this tool, so this run is incomplete";
            if (judgedNothing())
                return PROBLEM_MARK + " " + counts
                       + " — nothing was judged, which is not a pass";
            return SUCCESS_MARK + " " + counts;
        }
    }

    /**
     * A result cell that can be read even when the column is too narrow for it.
     *
     * <h3>The tooltip is the whole point</h3>
     *
     * <p>A table of results is mostly columns that do not fit: an e-mail, a refusal that runs to a
     * sentence, a verdict carrying the two numbers it compared. The width is shared out by what the
     * headers and the first rows ask for, so the interesting cell is frequently the truncated one — and
     * a value you can see three characters of is a value you cannot check. Hovering gives the whole of
     * it, wrapped, rather than making somebody widen a column to read one line.
     *
     * <p>One {@link Tooltip} per cell, re-texted as the cell is recycled, rather than a new one per
     * update: a TableView builds a cell per visible row and reuses it for every row that scrolls
     * through, so allocating there is allocating per scroll tick.
     *
     * <p>It shows what is already on screen, only in full — the rows themselves are what the anonymous
     * speed bump gates, and it gates them before any of this.
     *
     * @param coloured whether this column carries verdict marks and should be drawn in their colours
     */
    private static TableCell<String[], String> readableCell(boolean coloured) {
        Tooltip tooltip = new Tooltip();
        tooltip.setWrapText(true);
        tooltip.setMaxWidth(520);
        return new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                if (empty || value == null || value.isBlank()) {
                    setTooltip(null);
                } else {
                    tooltip.setText(value);
                    setTooltip(tooltip);
                }
                // Re-decided per cell rather than cached: a theme flip rebuilds nothing here, and a
                // verdict left in the other theme's red is the one thing on screen that would be
                // hardest to see.
                if (coloured)
                    setTextFill(empty || value == null ? Theme.plain() : markColour(value));
                // ONE WEIGHT ACROSS THE GRID. Every other column of a result is drawn by valueCell,
                // which is bold, so a verdict left at regular would be the one lighter column in the
                // table -- the lightest thing on screen would be the one saying refused. Theme records
                // that a coloured span in this window needs the weight to reach its colour.
                setStyle("-fx-font-weight: bold;");
            }
        };
    }

    /**
     * One cell of a result grid: bold, and coloured by WHAT IT HOLDS.
     *
     * <p>Two kinds, and the colour is the whole of the difference. An identity is named --
     * {@code Organization 242} -- in the entity colour, as the explorer names it. Everything else is
     * a value, in {@link Theme#plain}: the same two-way split the statement above the table already
     * draws, where the names of things are coloured and the literals are not.
     *
     * <p>THE GRID USED TO TAKE WHITE AS THE CONTROL GAVE IT, which is not the window's white. A table
     * cell left alone is drawn in the stylesheet's text colour -- a grey derived from the control
     * base -- so values sat a shade under the statement quoting them, in a window where every other
     * white is Theme's. They are the window's colour now, at the weight this window gives text it
     * means you to read.
     *
     * <p>A VERDICT IS NEITHER, and keeps {@link #readableCell}: its red and green are a measurement,
     * saying the answer disagreed with the declaration, which is a different kind of statement from
     * the two this cell's colours make. It is bold like the rest, so the grid has one weight.
     *
     * <p>DRAWN AS THE EXPLORER DRAWS IT, in the entity colour and the same weight, because it is the
     * same fact about the same object: the grid saying {@code ID[Organization:242]} while the graph
     * beside it said {@code Organization 242} was one window with two spellings for one thing. The
     * text now comes from {@link dev.webfx.stack.db.query.cli.DqlEntityTable#name} for both.
     *
     * <p>Per ROW and not per column, because that is how it is recorded: a column of identities with
     * one null in it has a blank cell that names nothing, and a cell that names nothing is not
     * painted as though it did. Cells are recycled, so the fill is set on every pass -- a recycled
     * one that kept the last row's green would be the colour claiming an identity that is not there.
     *
     * <p>Re-asked from Theme at render time, like every other painted cell here, so a flip repaints.
     */
    /**
     * Makes a drawn identity open the graph at the object it names.
     *
     * <p>The grid says {@code Country 77} and the explorer says {@code Country 77}, so the one is
     * plainly the other written in a different place; this is the step from the one to the other that
     * a reader would otherwise take by hand — press Tree, open the right row, read down it.
     *
     * <p>The hand and the underline are the whole of the affordance. A coloured word in a grid is not
     * obviously a thing to press, and this window has coloured words that are not.
     */
    private void opensOnto(javafx.scene.Node node, ResultView view, int row, String target) {
        node.setCursor(javafx.scene.Cursor.HAND);
        node.setOnMouseClicked(click -> {
            if (click.getButton() == javafx.scene.input.MouseButton.PRIMARY
                && click.getClickCount() == 1)
                reveal(view, row, target);
        });
        node.setOnMouseEntered(entered -> underline(node, true));
        node.setOnMouseExited(exited -> underline(node, false));
    }

    /** The same node, saying nothing: what a recycled cell must be left as. */
    private static void notALink(javafx.scene.Node node) {
        node.setCursor(null);
        node.setOnMouseClicked(null);
        node.setOnMouseEntered(null);
        node.setOnMouseExited(null);
        underline(node, false);
    }

    /** Text and Labeled both underline, and share no type that says so. */
    private static void underline(javafx.scene.Node node, boolean on) {
        if (node instanceof javafx.scene.text.Text text)
            text.setUnderline(on);
        else if (node instanceof javafx.scene.control.Labeled labeled)
            labeled.setUnderline(on);
    }

    /**
     * Opens the graph on one object, named as the grid named it.
     *
     * <p>The row is opened whatever happens, because the row is where the reader was: clicking a name
     * in row 7 and landing anywhere but row 7 would be the window losing their place. The object is
     * then looked for UNDER THAT ROW, so the answer is the one in front of them and not the same
     * entity reached through somebody else's row.
     *
     * <p>Found or not found, the row ends up open and selected. Not finding it is possible — the graph
     * is only what the query loaded — and leaving the reader on a closed tree would tell them nothing
     * about why.
     */
    private void reveal(ResultView view, int row, String target) {
        showExplorer(view);
        TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> root = view.explorer.getRoot();
        if (root == null || row < 0 || row >= root.getChildren().size())
            return;
        TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> rowItem = root.getChildren().get(row);
        rowItem.setExpanded(true);
        // THE ROW ITSELF IS AN ANSWER. The id column names the row's own entity, so the thing clicked
        // is sometimes the line the search would start under rather than anything beneath it.
        TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> found =
            target.equals(rowItem.getValue().label()) ? rowItem : findUnder(rowItem, target);
        if (found == null)
            found = rowItem;
        for (TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> above = found.getParent(); above != null; above = above.getParent())
            above.setExpanded(true);
        found.setExpanded(true);
        view.explorer.getSelectionModel().select(found);
        view.explorer.scrollTo(view.explorer.getRow(found));
    }

    /** How deep under a row an object is looked for. */
    private static final int REVEAL_DEPTH = 4;

    /**
     * The nearest line under that row naming that object, or null.
     *
     * <p><b>Breadth first, bounded, and remembering where it has been — because this graph has cycles.</b>
     * A document's person's primary document is that document, so a walk that followed every link
     * would not finish. The depth stops a wide answer from growing half the store to find nothing, and
     * the seen set stops a ring from being walked twice; asking for children is what BUILDS them, so
     * both limits are limits on work and not only on time.
     *
     * <p>Nearest, because an object reachable two ways should be shown by the shorter one: that is the
     * one the reader can see is the same fact.
     */
    private static TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> findUnder(TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> from, String target) {
        java.util.Deque<TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node>> queue = new java.util.ArrayDeque<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        queue.add(from);
        for (int depth = 0; depth < REVEAL_DEPTH && !queue.isEmpty(); depth++)
            for (int width = queue.size(); width > 0; width--) {
                TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> at = queue.poll();
                for (TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> child : at.getChildren()) {
                    dev.webfx.stack.db.query.cli.DqlEntityTree.Node node = child.getValue();
                    if (node.link() && target.equals(node.target()))
                        return child;
                    if (node.link() && seen.add(node.target()))
                        queue.add(child);
                }
            }
        return null;
    }

    /**
     * A group's members, each drawn as it would be in a cell of its own.
     *
     * <p>FLATTENED, because the header above already says what the shape is:
     * {@code country.(name, continent.name)} heads the column, so the cell's job is the values, not
     * a second rendering of the structure. A nested group contributes its own members in order.
     *
     * <p>An absent member contributes nothing rather than an empty slot -- the separators are between
     * what is there, so a country with no continent recorded reads as one name and not as a name
     * followed by a dangling dot.
     */
    /**
     * The box a yes or a no is drawn as.
     *
     * <p>ON A COLUMN THAT CAN BE WRITTEN, ONE CLICK IS THE WHOLE EDIT. Everywhere else a cell is
     * opened by double-clicking it, and a flag that kept that gesture cost three clicks to change:
     * two to open the editor, one to toggle the box it put there. A box nobody can click is not a
     * checkbox, it is a picture of one.
     *
     * <p>The stray click that this invites costs nothing it cannot take back. A toggle is a change
     * WAITING, washed amber and sent only when the writes are sent; and clicking it back removes it
     * outright rather than queueing a second change, because {@code DqlEntityEdit.write} drops a
     * value equal to the one the row already holds.
     *
     * <p>Where the column cannot be written the box stays a picture: mouse-transparent rather than
     * disabled, since a disabled box is greyed, which reads as "this one cannot be set" when what is
     * true is "this one is not set from here".
     *
     * @param reads   what the cell now says, pending change included, or null when it says nothing
     * @param toggled what to do with the new value, or null where the column cannot be written
     */
    private static javafx.scene.Node tick(String reads, java.util.function.Consumer<Boolean> toggled) {
        javafx.scene.control.CheckBox box = new javafx.scene.control.CheckBox();
        box.setSelected(Boolean.parseBoolean(reads));
        // THE TICK'S COLOUR IS PINNED IN Theme.BASE_CSS, for every box in the window and not this one.
        // It was pinned here, in a style string built from Theme.plain() at the moment the cell was
        // made -- which fixed Modena's hover ladder and introduced a worse bug in its place: the ink
        // was whichever theme the window had STARTED in, so a flip to dark left a black tick on a
        // dark box and nothing redrew it. The stylesheet has neither failure, and covers the eight
        // boxes this line never reached. Theme.BASE_CSS says why the ladder needs pinning at all.
        box.setMouseTransparent(toggled == null);
        // NEVER A TAB STOP. A grid of flags would otherwise put one between every cell and the next,
        // and the key that moves across a table is the arrow key.
        box.setFocusTraversable(false);
        if (toggled != null)
            box.setOnAction(fired -> toggled.accept(box.isSelected()));
        return box;
    }

    private HBox groupBox(ResultView view, int row, dev.webfx.stack.db.query.cli.DqlEntityTable.Value value) {
        HBox flow = new HBox();
        flow.setAlignment(Pos.CENTER_LEFT);
        java.util.List<dev.webfx.stack.db.query.cli.DqlEntityTable.Value> members = new java.util.ArrayList<>();
        collect(view, row, value, members);
        for (int i = 0; i < members.size(); i++) {
            if (i > 0)
                flow.getChildren().add(gap(dev.webfx.stack.db.query.cli.DqlEntityTable.Value.JOIN));
            dev.webfx.stack.db.query.cli.DqlEntityTable.Value member = members.get(i);
            // A CHANGE WAITING ON ONE OF THESE MEMBERS IS SHOWN HERE, as the graph's folded row
            // shows it: a group cell is several fields drawn in one place, and a field that has
            // been changed reads the same here as it does in the column of its own. Unquoted,
            // unlike the graph's preview -- this cell joins its members with a separator rather
            // than writing them as `name: value`, so there is nothing for quotes to disambiguate.
            String waiting = member.path() == null ? null : changedAt(view, row, member.path());
            String reads = waiting != null ? waiting : member.text();
            javafx.scene.text.Text drawn = piece(reads,
                member.isReference() ? Theme.syntax().entity() : Theme.plain(), true);
            // A CHANGED MEMBER IS NO LONGER WHAT IT NAMED. Re-pointing a link is not something this
            // tool does, so a member that has been typed over is a value, and following it to the
            // entity it used to name would open the wrong thing.
            if (member.isReference() && waiting == null)
                opensOnto(drawn, view, row, member.text());
            flow.getChildren().add(drawn);
        }
        return flow;
    }

    /** What a change waiting on that path reads, or null when none waits. */
    private static String changedAt(ResultView view, int row, String path) {
        dev.webfx.stack.db.query.cli.DqlEntityEdit session = sessionOf(view.shown);
        return session == null || row < 0 || path == null ? null : session.changedText(row, path);
    }

    /**
     * Every member with something to show, in order, descending into nested groups.
     *
     * <p>A member held nothing and so was left out; now something has been typed into it, and
     * leaving it out would make the change invisible in this cell while the column of its own
     * showed it. So a member with a change waiting on it is shown whether or not it was empty —
     * which also keeps the separators honest, since the thing being punctuated now exists.
     */
    private static void collect(ResultView view, int row,
                                dev.webfx.stack.db.query.cli.DqlEntityTable.Value value, java.util.List<dev.webfx.stack.db.query.cli.DqlEntityTable.Value> members) {
        if (value.kind() == dev.webfx.stack.db.query.cli.DqlEntityTable.Value.Kind.GROUP && value.parts() != null) {
            for (dev.webfx.stack.db.query.cli.DqlEntityTable.Value part : value.parts())
                collect(view, row, part, members);
            return;
        }
        if (!value.text().isEmpty() || changedAt(view, row, value.path()) != null)
            members.add(value);
    }

    /**
     * The session behind whichever reading is on screen.
     *
     * <p>A CHANGE BELONGS TO THE TAB, not to one reading of it. Only the drawn reading can be written
     * to — its columns are the statement's fields — but pressing Raw must not make a pending change
     * disappear from the screen, which is precisely the state this window must never be in. So the raw
     * reading is asked, and it points back at the drawn one it was paired with.
     */
    private static dev.webfx.stack.db.query.cli.DqlEntityEdit sessionOf(Result result) {
        if (result == null)
            return null;
        if (result.edit() != null)
            return result.edit();
        return result.alternate() == null ? null : result.alternate().edit();
    }

    /**
     * Dates written and read the one way, for a cell's picker.
     *
     * <p>ISO-8601, because that is what {@code DqlEntityEdit} accepts and what the grid draws. The
     * default converter would use the machine's locale, which puts the day first here and the month
     * first in another country - two readings of 05/06/2027, and nothing on screen to say which was
     * meant. Unreadable text answers null rather than throwing: the cell sends what was typed in that
     * case, so the refusal comes from the one place that refuses values.
     */
    private static javafx.util.StringConverter<java.time.LocalDate> isoDates() {
        return new javafx.util.StringConverter<>() {
            @Override
            public String toString(java.time.LocalDate date) {
                return date == null ? "" : date.toString();
            }

            @Override
            public java.time.LocalDate fromString(String text) {
                String typed = text == null ? "" : text.trim();
                if (typed.isEmpty())
                    return null;
                try {
                    return java.time.LocalDate.parse(typed);
                } catch (java.time.DateTimeException notADate) {
                    return null;
                }
            }
        };
    }

    /**
     * Writes what was typed into a cell of the grid, and says whether it was taken.
     */
    private boolean applyEdit(ResultView view, Result result, int row, int column, String typed) {
        dev.webfx.stack.db.query.cli.DqlEntityEdit session = result.edit();
        return session != null && row >= 0
            && tookEdit(view, session.set(row, column, typed));
    }

    /** The same, for a dotted path from a row — how the graph names the thing being written to. */
    private boolean applyEdit(ResultView view, Result result, int row, String path, String typed) {
        dev.webfx.stack.db.query.cli.DqlEntityEdit session = result.edit();
        return session != null && row >= 0
            && tookEdit(view, session.set(row, path, typed));
    }

    /**
     * What to do about one answer from the session.
     *
     * <p>A REFUSAL IS SAID OUT LOUD, in the status bar, in the session's own words. The alternative --
     * a cell that quietly snaps back to what it held -- is indistinguishable from a mis-click, and the
     * reader is left to guess whether the field will not take that value or whether the window missed
     * the keystroke.
     */
    private boolean tookEdit(ResultView view, dev.webfx.stack.db.query.cli.DqlEntityEdit.Change change) {
        if (!change.accepted()) {
            // A REFUSED VALUE IS A PROBLEM, and the status line only paints one white-on-red when it
            // is marked as one. The cell has snapped back to what it held, so the refusal is the only
            // thing on screen that says why — it should not read like a note.
            status.setText(PROBLEM_MARK + " " + change.problem());
            return false;
        }
        syncEditStrip(view);
        return true;
    }

    /**
     * Puts the strip where it belongs for what this tab is holding, and redraws both views.
     *
     * <p>BOTH, every time, because one object shows up in both: a name changed in the grid is the same
     * name the graph has open two rows down, and refreshing only the one in front would leave the
     * other saying something that is no longer true the moment it is looked at.
     */
    private void syncEditStrip(ResultView view) {
        dev.webfx.stack.db.query.cli.DqlEntityEdit session = sessionOf(view.shown);
        int waiting = session == null ? 0 : session.waitingCount();
        boolean pending = session != null && session.hasChanges() && waiting > 0;
        // WHO AND WHERE, not just how many. This window's whole arrangement rests on never letting a
        // reader forget which caller and which host they are working as, and that matters more at the
        // moment of a write than at any other -- see ResultOrigin.
        String who = view.origin.describe();
        // THE WORD, beside the colour and the border's thickness. Three channels for the one fact
        // that decides what a mistake costs here, because colour alone fails a red-green deficiency
        // and a thickness alone fails a glance -- the same rule the pad's own band is built on.
        ServerEnvironment environment = environmentOf(view);
        String where = environment == ServerEnvironment.UNKNOWN ? "" : " · " + environment.label();
        view.showEditStrip(pending
            ? waiting + (waiting == 1 ? " change waiting" : " changes waiting")
              + (who.isBlank() ? "" : " · " + who) + where
            : null);
        styleEditStrip(view);
        view.table.refresh();
        view.explorer.refresh();
    }

    /**
     * Gives one tab's strip the colour of the server it would write to.
     *
     * <p>Coloured by the server the ROWS CAME FROM, not by wherever the picker points now. These
     * changes are against those rows: moving the picker does not move them, and a strip that turned
     * red because somebody glanced at production in another tab would be saying something untrue about
     * the changes under it. Saving while the picker has moved is refused outright — see
     * {@link #callerMoved} — so the strip never has to describe a write that cannot happen.
     */
    private void styleEditStrip(ResultView view) {
        if (view == null)
            return;
        ServerEnvironment environment = environmentOf(view);
        view.paintEditStrip(Theme.serverPanel(environment), Theme.serverFrame(environment),
                            Theme.serverFrameWidth(environment));
    }

    /**
     * Every open tab's strip, for when the server or the theme changes under them.
     *
     * <p>A strip is per tab and the server is not: switching the picker from staging to production
     * with changes waiting in three tabs must recolour all three, not the one in front. Called from
     * {@link #styleServerMark}, which already runs on both of those.
     */
    /**
     * Which kind of server a tab's changes belong to: where its rows were READ.
     *
     * <p>Falls back to the picker only for a tab with no origin recorded, which is a tab nothing was
     * read into and therefore a tab with nothing to save.
     */
    private ServerEnvironment environmentOf(ResultView view) {
        String server = view == null ? null : view.origin.server();
        if (server == null || server.isBlank())
            server = serverBox == null ? "" : serverBox.getEditor().getText();
        return ServerEnvironment.of(server);
    }

    private void styleEditStrips() {
        if (results == null)
            return;
        for (javafx.scene.control.Tab each : results.getTabs())
            if (each.getUserData() instanceof ResultView view)
                styleEditStrip(view);
    }

    /** Drops everything pending. Nothing underneath was ever altered, so there is nothing to put back. */
    private void cancelEdits(ResultView view) {
        dev.webfx.stack.db.query.cli.DqlEntityEdit session = sessionOf(view.shown);
        if (session == null)
            return;
        int dropped = session.waitingCount();
        session.cancel();
        syncEditStrip(view);
        status.setText(dropped == 0 ? "There was nothing waiting."
            : dropped + (dropped == 1 ? " change" : " changes") + " dropped — the rows read as they"
              + " were read.");
    }

    /**
     * Shows what would be sent, and sends it if that is confirmed.
     *
     * <p>THE PREVIEW IS GENERATED, NOT DESCRIBED. It comes from the same call the submit makes, so the
     * statements on screen are the statements that go; a dialog that summarised the changes in prose
     * would be a second account of them, and the one failure a confirmation must not have is
     * disagreeing with what it confirms.
     */
    private void saveEdits(ResultView view) {
        Result result = view.shown;
        dev.webfx.stack.db.query.cli.DqlEntityEdit session = sessionOf(result);
        if (session == null || !session.hasChanges()) {
            syncEditStrip(view);
            return;
        }
        // A TRANSACTION IS THE PAD'S BUFFER, AND THESE DO NOT JOIN IT. Sending them while one is open
        // would put them in the database BEFORE writes the operator typed earlier and has not committed
        // -- the opposite order to the one the screen shows. Refused in words rather than sent anyway,
        // and refused rather than silently buffered, because buffering them would need the transaction
        // and this session to agree about what has been cancelled and what has gone, and they have no
        // way to.
        if (writeBatch.isOpen()) {
            status.setText(PROBLEM_MARK + " A transaction is open with " + writeBatch.describeSize()
                + " waiting, and"
                + " these changes would not join it — they would reach the database first. Commit the"
                + " transaction or roll it back, then save these.");
            return;
        }
        // AND THE WINDOW MUST STILL BE THE CALLER THOSE ROWS WERE READ AS. asCaller runs as whoever
        // the PICKER names now, not as the origin -- so reading rows as one slot, switching the picker,
        // and pressing Save would have sent the changes as somebody else, possibly at another host,
        // while the dialog above them said "as" the caller they were read as. That is the quiet
        // substitution this whole window is arranged to prevent, and the pad already refuses it for a
        // transaction's buffered writes; this is the same act on the same grounds.
        String moved = callerMoved(view);
        if (moved != null) {
            status.setText(PROBLEM_MARK + " " + moved);
            return;
        }
        java.util.List<String> statements;
        try {
            statements = session.preview();
        } catch (RuntimeException cannotShow) {
            // NOT SENT. If this tool cannot say what it is about to do, it does not do it.
            status.setText(PROBLEM_MARK + " These changes could not be turned into statements, so"
                           + " nothing was sent: "
                           + cannotShow);
            return;
        }
        if (statements.isEmpty()) {
            status.setText("There is nothing to send.");
            syncEditStrip(view);
            return;
        }
        int count = statements.size();
        view.saveEdits.setDisable(true);
        // A WORKER, AND THE WHOLE THING INSIDE asCaller -- the confirmation included, which is why the
        // dialog is asked through askOnFxThread rather than shown here. The connection and the restored
        // session live exactly as long as that call: ask first and send after it returns, and the send
        // goes out with no session restored, as whoever the next call happens to restore. executeWrite
        // is built this way for the same reason, and this is the same act.
        new Thread(() -> {
            try {
                sendEdits(view, session, statements, count);
            } catch (Exception refused) {
                // THE CHANGES STAY WAITING. A refused write is usually one value the server would not
                // take, and dropping the other nine because of it would make the operator type them
                // all again.
                Platform.runLater(() -> notSent(view, refused));
            } finally {
                Platform.runLater(() -> view.saveEdits.setDisable(false));
            }
        }, "kbs-cli-save").start();
    }

    /**
     * Asks, then sends — <b>both inside the caller's own connection</b>.
     *
     * <p>A METHOD, for the reason {@code executeBound} gives about routing: the one thing this must not
     * get wrong is sending as somebody other than the caller the rows were read as, and a rule inside a
     * thread body cannot be asked a question. Here it can — a check points the window at no server at
     * all and gets back the refusal only the WRITE door gives, which is how it knows the save went
     * through that door rather than straight to the submit service.
     */
    private void sendEdits(ResultView view, dev.webfx.stack.db.query.cli.DqlEntityEdit session,
                           java.util.List<String> statements, int count) throws Exception {
        asCaller(() -> {
            if (!askOnFxThread(() -> confirmEdits(view, statements))) {
                Platform.runLater(() -> status.setText("Cancelled. Nothing was sent."));
                return null;
            }
            int changed = session.submitAndWait(timeoutMillis);
            Platform.runLater(() -> {
                syncEditStrip(view);
                status.setText(SUCCESS_MARK + " "
                    + count + (count == 1 ? " statement" : " statements") + " sent, "
                    + changed + (changed == 1 ? " row" : " rows") + " changed"
                    + (view.origin.describe().isBlank() ? "" : ", as " + view.origin.describe()));
            });
            return null;
        });
    }

    /**
     * Why these changes may not be sent as the window now stands, or null when they may.
     *
     * <p>Asks the three questions a caller is made of, in the order they go wrong: is it the same KIND
     * of caller (a visitor is not a slot), is it the same slot, and does that slot still hold the same
     * session at the same host — the last through {@link #originStillLive}, which already knows that a
     * slot is only a name over a username, an arm and a server.
     *
     * <p>Refused rather than re-aimed. Pointing the picker back at the origin itself would be this
     * window deciding, on a write, which caller the operator meant; the pad refuses the same thing in
     * the same words, and the remedy — the Caller button on the tab — is one press away.
     */
    private String callerMoved(ResultView view) {
        if (view == null || !view.origin.known())
            return null;              // nothing was recorded, so there is nothing to disagree with
        String were = view.origin.describe();
        if (view.origin.anonymous() != anonymousCaller)
            return "These rows were read as " + were + ", and the window is now " + identityNow()
                 + ". Sending them would write as somebody other than the caller they were read as."
                 + " Switch back with the tab's Caller button, then save.";
        if (!anonymousCaller && !java.util.Objects.equals(selectedSlot, view.origin.slot()))
            return "These rows were read as " + were + ", and the window is now " + identityNow()
                 + ". Sending them would write as somebody other than the caller they were read as."
                 + " Switch back with the tab's Caller button, then save.";
        if (!originStillLive(view))
            return "These rows were read as " + were + ", and that session is no longer the one this"
                 + " window holds — the slot, the host or the account behind it has changed. Sign in"
                 + " as that caller again, then save.";
        return null;
    }

    /**
     * Says a write did not happen — <b>white on red</b>, and with what is waiting redrawn.
     *
     * <p>A METHOD, and not three lines inside the worker's catch, so a check can ask it the question
     * that matters: a refusal reaches this bar through {@link #PROBLEM_MARK}, and a message written
     * without one arrives looking like a note. This one was: the rows on screen still show the typed
     * values, so a refusal read as ordinary text leaves somebody believing the database holds what
     * they are looking at. Reported from the real window, in a screenshot of it.
     */
    private void notSent(ResultView view, Throwable refused) {
        status.setText(PROBLEM_MARK + " Not sent: " + messageOf(refused)
                       + " — the changes are still waiting.");
        syncEditStrip(view);
    }

    /** What a failure says, with its class where it says nothing. */
    private static String messageOf(Throwable failure) {
        if (failure == null)
            return "no reason given";
        String said = failure.getMessage();
        return said == null || said.isBlank() ? failure.getClass().getSimpleName() : said;
    }

    /**
     * The last thing between a typed value and the database.
     *
     * <p>Names the caller and the host in the header, for the reason the result strip does: the window
     * makes switching identity a one-click affair, and the one moment it must be impossible to be
     * wrong about who you are is the moment something is written.
     */
    private boolean confirmEdits(ResultView view, java.util.List<String> statements) {
        return editDialog(view, statements).showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    /**
     * Builds that dialog without showing it — <b>so that what it says can be read by something other
     * than a person.</b>
     *
     * <p>Shown and built in one method, the only way to find out whether this dialog holds the
     * statements that are about to go would be to look at it, and a confirmation that silently stopped
     * matching what follows it is exactly the failure nobody would see by looking.
     */
    private Alert editDialog(ResultView view, java.util.List<String> statements) {
        int count = statements.size();
        String what = count + (count == 1 ? " statement" : " statements");
        Alert alert = themedAlert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(stage);
        alert.setTitle("Send " + what);
        String who = view.origin.describe();
        alert.setHeaderText("Send " + what + (who.isBlank() ? "?" : " as " + who + "?"));
        // COLOURED BY THE SAME LEXER THE EDITOR USES, not by a second set of rules written here. The
        // reader has spent the whole session learning that purple is a keyword, teal is a class and
        // orange is a field; a preview in flat black would ask them to read the most consequential
        // text in the window with none of that. DqlColouring.spans is a pure function of the line, so
        // the dialog and the pad cannot drift into two opinions about what a word is.
        javafx.scene.text.TextFlow shown = new javafx.scene.text.TextFlow();
        int lines = 0;
        for (String statement : statements)
            for (String line : statement.split("\n", -1)) {
                if (lines > 0)
                    shown.getChildren().add(new javafx.scene.text.Text("\n"));
                colourInto(shown, line);
                lines++;
            }
        javafx.scene.control.ScrollPane scroller = new javafx.scene.control.ScrollPane(shown);
        scroller.setFitToWidth(true);
        scroller.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        // AND THE SERVER IS SAID AGAIN HERE, in the colour the strip behind this dialog is already
        // wearing. The strip is what the reader saw while typing; this is where they commit, and it
        // is a separate window that covers the strip up. Carrying the colour across means the last
        // surface before OK is not the one surface that stopped saying which database it writes to.
        //
        // The same three channels as the strip, for the same reason: colour, which a reader may not
        // distinguish; THICKNESS, which does not depend on seeing colour at all; and the WORD in the
        // header above, which does not depend on seeing. Any one of the three carries it alone.
        ServerEnvironment environment = environmentOf(view);
        javafx.scene.layout.VBox framed = new javafx.scene.layout.VBox(scroller);
        framed.setStyle("-fx-background-color: " + Theme.serverPanel(environment) + ";"
            + " -fx-border-color: " + Theme.serverFrame(environment) + ";"
            + " -fx-border-width: " + Theme.serverFrameWidth(environment) + ";");
        framed.setPadding(new Insets(8));
        // ROOM FOR WHAT IS THERE, up to a ceiling. A dialog sizes its content down to the content's
        // minimum, so without a floor a two-statement preview came up showing one statement and a
        // scrollbar -- and what is being approved should be on screen, not reachable.
        double height = Math.min(320, Math.max(84, lines * 19 + 16));
        scroller.setPrefViewportHeight(height);
        scroller.setMinHeight(height);
        scroller.setPrefViewportWidth(560);
        alert.getDialogPane().setContent(framed);
        // CANCEL IS THE DEFAULT, the rule confirmWrite states and for its reason: Enter and Escape then
        // agree, and both do the harmless thing. The other button changes rows in a real database and
        // is meant to be pressed on purpose. This dialog had OK as the default until the picture of it
        // showed OK lit — one Enter from a window the reader had not finished reading.
        Button cancel = (Button) alert.getDialogPane().lookupButton(ButtonType.CANCEL);
        if (cancel != null)
            cancel.setDefaultButton(true);
        Button ok = (Button) alert.getDialogPane().lookupButton(ButtonType.OK);
        if (ok != null) {
            ok.setDefaultButton(false);
            // IT SAYS WHAT IT DOES. "OK" answers no question; the header above asks one — "Send 2
            // statements as anonymous … ?" — and this is the word that answers it. Not "Submit",
            // which is this system's WIRE word (SubmitArgument, submitChanges, the submit
            // interceptor): it names the mechanism rather than what the reader is doing, and in
            // ordinary use it means handing something over for consideration. These execute.
            ok.setText("Send");
            // AND IT WEARS THE SERVER, like everything else on this dialog. Not red always: red
            // means PRODUCTION in this window, and a red button inside a green frame on every
            // staging save would spend that meaning on the saves where it does not apply — so by
            // the time it mattered, it would have been taught as decoration. Red here is red
            // BECAUSE it is production.
            String fill = Theme.serverFill(environment);
            if (fill != null)
                ok.setStyle("-fx-background-color: " + fill + ";"
                    // Stated, not inherited: a control on a strong fill that keeps the theme's own
                    // ink is the light-theme button nobody can read.
                    + " -fx-text-fill: " + Theme.serverFillInk() + ";"
                    + " -fx-font-weight: bold;");
        }
        return alert;
    }

    /**
     * Lays one line of a statement into a flow, each span in the colour the editor would give it.
     *
     * <p>Values under a statement — the indented {@code $1=…} and batch rows — are NOT lexed. They are
     * data, not DQL, and running them through a DQL lexer would colour a member's name because it
     * happens to match a field: a reader checking a preview would see a value wearing the colour of a
     * column.
     *
     * <p>They take the ink the GRID writes a value in — plain and bold, as {@code groupBox} draws a
     * cell — because that is what they are: the same values, moved from the row into the sentence
     * that is about to change them. Muted ink was the wrong borrowing. It says "this is about the
     * thing above it", which is true of a footnote and false of the only part of this dialog a
     * reader has to check character by character before pressing OK.
     */
    private void colourInto(javafx.scene.text.TextFlow flow, String line) {
        Theme.Syntax tones = Theme.syntax();
        if (line.startsWith(" ") || line.isBlank()) {
            // The $1= LABELS take the parameter colour even here, so the eye can run from a
            // placeholder in the line above straight to the value that fills it. The VALUE after the
            // = is plain: it is data, and giving it a SYNTAX colour is what this refuses to do —
            // plain is not one, it is the window's own ink for a value.
            plainInto(flow, line, Theme.plain(), tones, true);
            return;
        }
        java.util.List<dev.webfx.stack.db.query.cli.DqlColouring.Span> spans;
        try {
            spans = dev.webfx.stack.db.query.cli.DqlColouring.spans(line, previewWords());
        } catch (RuntimeException cannotLex) {
            // A PREVIEW IS NEVER WORTH A CRASH. Uncoloured text still says what will be sent.
            spans = java.util.List.of();
        }
        Theme.Syntax palette = Theme.syntax();
        int at = 0;
        for (dev.webfx.stack.db.query.cli.DqlColouring.Span span : spans) {
            if (span.start() > at)
                plainInto(flow, line.substring(at, span.start()), Theme.plain(), palette, false);
            javafx.scene.paint.Color ink = switch (span.kind()) {
                case KEYWORD -> palette.keyword();
                case CLASS -> palette.entity();
                case FIELD -> palette.field();
                case PARAMETER -> palette.parameter();
                case COMMENT -> palette.comment();
            };
            // BOLD FOR WHAT THE LEXER RECOGNISED, the same reason the editor gives at length: a thin
            // stroke in a monospaced face never reaches its own colour, so weight is what buys a
            // coloured span the contrast its palette entry was measured at.
            flow.getChildren().add(run(line.substring(span.start(), span.end()), ink, true));
            at = span.end();
        }
        if (at < line.length())
            plainInto(flow, line.substring(at), Theme.plain(), palette, false);
    }

    /**
     * Lays out text the DQL lexer did not claim, picking out {@code $1}-style placeholders.
     *
     * <p>The lexer does not know this notation, because it is not DQL: the preview writes it over the
     * statement's own {@code ?}s so a reader can match a value to the column it lands in without
     * counting question marks. Colouring it as a parameter is what makes that matching a glance
     * rather than a count — the placeholder in the statement and the {@code $1=} below it are then
     * the same colour, and nothing else on the line is.
     */
    private void plainInto(javafx.scene.text.TextFlow flow, String text,
                           javafx.scene.paint.Color ordinary, Theme.Syntax palette, boolean bold) {
        java.util.regex.Matcher marks = java.util.regex.Pattern.compile("\\$\\d+").matcher(text);
        int at = 0;
        while (marks.find()) {
            if (marks.start() > at)
                flow.getChildren().add(run(text.substring(at, marks.start()), ordinary, bold));
            flow.getChildren().add(run(marks.group(), palette.parameter(), true));
            at = marks.end();
        }
        if (at < text.length())
            flow.getChildren().add(run(text.substring(at), ordinary, bold));
    }

    /** One coloured piece of a previewed statement, in the window's monospaced face. */
    private static javafx.scene.text.Text run(String text, javafx.scene.paint.Color ink, boolean bold) {
        javafx.scene.text.Text piece = new javafx.scene.text.Text(text);
        piece.setFill(ink);
        piece.setFont(bold
            ? javafx.scene.text.Font.font(Fonts.mono(), javafx.scene.text.FontWeight.BOLD, 13)
            : javafx.scene.text.Font.font(Fonts.mono(), 13));
        return piece;
    }

    /**
     * The class and field names the preview's colourer knows, read once.
     *
     * <p>Built from the model rather than per dialog: it is the same vocabulary for the life of the
     * window, and asking the model for it on every line of every preview would be work repeated for
     * an answer that cannot change.
     */
    private dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary previewWords() {
        if (previewWords == null)
            try {
                previewWords = dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary.of(KbsDataSource.ID);
            } catch (RuntimeException noModel) {
                previewWords = dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary.EMPTY;
            }
        return previewWords;
    }

    private dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary previewWords;

    private TableCell<String[], String> valueCell(ResultView view, Result result, int column,
                                                  java.util.Map<String[], Integer> rowIndex) {
        boolean numeric = result.isNumeric(column);
        // ASKED ONCE PER COLUMN, not per cell: whether a column writes anywhere is a property of the
        // statement, and asking the model about it on every redraw of every cell would be work done
        // thousands of times over for an answer that cannot change.
        boolean writable = result.editable() && result.edit().editable(column);
        Tooltip tooltip = new Tooltip();
        tooltip.setWrapText(true);
        tooltip.setMaxWidth(520);
        return new TableCell<>() {

            /**
             * Which row of the ANSWER this cell is drawn from — not where it sits on screen.
             *
             * <p>Found by the identity of the row it is in, so a sort moves the cell and not the fact.
             * -1 while the row has no item yet, which every reader below is bounds-safe against.
             */
            private int answerRow() {
                javafx.scene.control.TableRow<String[]> line = getTableRow();
                String[] item = line == null ? null : line.getItem();
                Integer at = item == null ? null : rowIndex.get(item);
                return at == null ? -1 : at;
            }

            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                // LEAVE AN OPEN EDITOR ALONE. A redraw while somebody is editing must not take the
                // control out from under the hand using it, nor write the old reading back over it:
                // for a flag the control IS the graphic, and the cell would end up saying in text
                // what the box beside it is already saying.
                if (isEditing())
                    return;
                int row = answerRow();
                // WHAT THE CELL NOW READS, which is not always what the answer held. A change is kept
                // by the session rather than written back into the rows, so the answer as it was read
                // stays whole — and this is where the two meet, for everything drawn below.
                String shown = empty ? null : nowReads(result, row, column, value);
                setText(shown);
                if (shown == null || shown.isBlank()) {
                    setTooltip(null);
                } else {
                    tooltip.setText(shown);
                    setTooltip(tooltip);
                }
                dev.webfx.stack.db.query.cli.DqlEntityTable.Value held = result.valueAt(row, column);
                // A GROUP IS SEVERAL VALUES IN ONE CELL, so it is drawn as several: each member in
                // the colour its own kind earns, the way it would be drawn in a column of its own.
                // One string could not say that -- which is how `country.(name, continent.name)` came
                // to print an array's address.
                if (!empty && held != null && held.kind() == dev.webfx.stack.db.query.cli.DqlEntityTable.Value.Kind.GROUP) {
                    setText(null);
                    // IN A BOX THAT SAYS WHERE IT STOPPED. A cell clips its graphic at its own edge,
                    // tidily and silently, so a group too wide for its column used to end mid-word and
                    // read as a value that was simply short. The tooltip has always carried the whole
                    // of it; this is what says there is a whole of it to ask for.
                    setGraphic(new CutToFit(groupBox(view, row, held), Pos.CENTER_LEFT));
                } else if (!empty && held != null && held.isBoolean()) {
                    // A YES OR NO IS A BOX, NOT A WORD. A column of "true" and "false" is read word
                    // by word; a column of boxes is read at a glance, which is what a reader scanning
                    // a flag column is actually doing. The text stays on the tooltip, and the printed
                    // grid and the delimited export are untouched -- they can only print.
                    //
                    // Drawn from `shown`, not from what the answer held, so a change waiting on this
                    // cell ticks the box here exactly as it changes the word elsewhere.
                    setText(null);
                    setGraphic(tick(shown, !writable ? null : set -> {
                        // The row is read again here, not captured above: a cell is recycled down the
                        // table, and the hand that clicks may be over a row the draw never saw.
                        int at = answerRow();
                        if (at >= 0)
                            applyEdit(view, result, at, column, String.valueOf(set));
                        updateItem(getItem(), isEmpty());
                    }));
                } else {
                    setGraphic(null);                 // the cell is recycled; a stale box would stay
                }
                boolean names = !empty && shown != null && !shown.isBlank()
                                && result.isReference(row, column);
                // A DRAWN IDENTITY OPENS ONTO THE OBJECT IT NAMES. Cleared on every pass and not only
                // set on one: a cell is reused down the table, and a handler left behind would send a
                // reader to the row this cell showed before it scrolled.
                if (names)
                    opensOnto(this, view, row, shown);
                else
                    notALink(this);
                setTextFill(names ? Theme.syntax().entity() : Theme.plain());
                setStyle("-fx-font-weight: bold;");
                // A NUMBER IS READ FROM ITS LAST DIGIT, which is why every grid that shows them puts
                // them against the right edge: ranged that way the units line up under the units and
                // the eye can compare two rows without reading either. Text is read from its first
                // letter and stays where it starts.
                // A BOX IS CENTRED: it is a mark rather than a reading, so it has no first letter
                // to start at and no last digit to end on, and a column of them reads as a column
                // only when they sit under one another.
                setAlignment(!empty && held != null && held.isBoolean() ? Pos.CENTER
                             : numeric ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
                // AMBER UNDER A CELL THAT IS WAITING. Appended to the weight rather than put in place
                // of the ink, because the ink here already carries a meaning — teal names an object —
                // and a pending change must not be said by taking that away.
                if (!empty && row >= 0 && result.editable() && result.edit().waiting(row, column))
                    setStyle("-fx-font-weight: bold; -fx-background-color: " + Theme.pendingCell() + ";");
            }

            /**
             * Opens the cell for typing, with what it currently reads already in it.
             *
             * <p>SELECTED, so the first keystroke replaces rather than appends. Somebody opening a cell
             * to correct a value has one in mind; somebody extending one can press End.
             */
            @Override
            public void startEdit() {
                if (!writable || isEmpty())
                    return;
                super.startEdit();
                if (!isEditing())
                    return;
                int row = answerRow();
                dev.webfx.stack.db.query.cli.DqlEntityTable.Value held = result.valueAt(row, column);
                if (held != null && held.isBoolean()) {
                    // THE SAME BOX, NOW UNDER THE HAND. A flag has two values and the editor that
                    // asked for them as text was asking the reader to spell out what the cell was
                    // already drawing -- and to spell it the one way the parser accepts.
                    //
                    // The toggle IS the decision, so it commits: there is nothing further to
                    // confirm, the way there is when a word is half typed. Escape and Enter close
                    // without committing, because a flag nobody toggled has not been edited.
                    //
                    // Committing it instead would in fact be harmless -- DqlEntityEdit.write drops a
                    // value equal to the one the row already holds, naming "a cell opened and shut
                    // with Enter" as the case it is there for. Cancelling does not lean on that: a
                    // guard in another module is a good safety net and a poor reason for this cell to
                    // send something it has no reason to send.
                    javafx.scene.control.CheckBox box = new javafx.scene.control.CheckBox();
                    box.setSelected(Boolean.parseBoolean(nowReads(result, row, column, getItem())));
                    box.setOnAction(fired -> commitEdit(String.valueOf(box.isSelected())));
                    box.setOnKeyPressed(key -> {
                        if (key.getCode() == javafx.scene.input.KeyCode.ESCAPE
                            || key.getCode() == javafx.scene.input.KeyCode.ENTER)
                            cancelEdit();
                    });
                    setText(null);
                    setGraphic(box);
                    box.requestFocus();
                    return;
                }
                if (held != null && held.isDate()) {
                    // A CALENDAR WHERE A DATE IS WANTED, and still a box to type in. The editor takes
                    // 2026-12-25 and Enter, which is the fast path for somebody who already knows the
                    // date; the dropdown is for somebody who knows "the Friday before the retreat".
                    //
                    // ISO BOTH WAYS, by a converter of this window's own. JavaFX's default converter
                    // writes the machine's locale -- 25/12/2026 here -- which DqlEntityEdit refuses, so
                    // a date chosen from the calendar would have come back in a spelling the parser
                    // behind the cell will not take. One spelling, the one the grid already draws.
                    javafx.scene.control.DatePicker picker = new javafx.scene.control.DatePicker();
                    picker.setConverter(isoDates());
                    picker.getEditor().setText(getText() == null ? "" : getText());
                    // THE TEXT, not the picked value, is what is sent when there is no value: the
                    // converter answers null for anything it could not read, and committing that would
                    // CLEAR the field - silently, for a typo. Sending what was typed lets the session
                    // refuse it by name in the status bar, which is what every refusal here does.
                    picker.setOnAction(fired -> commitEdit(picker.getValue() != null
                        ? picker.getValue().toString() : picker.getEditor().getText()));
                    picker.setOnKeyPressed(key -> {
                        if (key.getCode() == javafx.scene.input.KeyCode.ESCAPE)
                            cancelEdit();
                    });
                    setText(null);
                    setGraphic(picker);
                    picker.getEditor().selectAll();
                    picker.getEditor().requestFocus();
                    return;
                }
                javafx.scene.control.TextField box = new javafx.scene.control.TextField(
                    getText() == null ? "" : getText());
                box.setOnAction(fired -> commitEdit(box.getText()));
                box.setOnKeyPressed(key -> {
                    if (key.getCode() == javafx.scene.input.KeyCode.ESCAPE)
                        cancelEdit();
                });
                setText(null);
                setGraphic(box);
                box.selectAll();
                box.requestFocus();
            }

            /** Puts the cell back exactly as it was drawn, box and all. */
            @Override
            public void cancelEdit() {
                super.cancelEdit();
                updateItem(getItem(), isEmpty());
            }

            /**
             * Hands what was typed to the session, THEN ends the edit.
             *
             * <p>That order is the point. The session decides whether the value is one the field can
             * hold, and the cell is then redrawn from what the session says it reads — so a refused
             * value leaves the cell showing what it showed before, rather than showing a number the
             * database never took.
             */
            @Override
            public void commitEdit(String typed) {
                applyEdit(view, result, answerRow(), column, typed);
                super.commitEdit(getItem());
                updateItem(getItem(), isEmpty());
            }
        };
    }

    /**
     * What a cell reads now: what somebody typed into it if anybody has, else what the answer held.
     *
     * <p>ONE FUNCTION FOR THE GRID AND THE GRAPH, because they are two views of ONE object. Editing
     * {@code name} in the grid and looking at {@code name} in the tree must not show two values, and
     * they would the moment each decided for itself where to read from.
     */
    private static String nowReads(Result result, int row, int column, String asRead) {
        if (!result.editable())
            return asRead;
        String changed = result.edit().changedText(row, column);
        return changed != null ? changed : asRead;
    }

    /**
     * A value with the declaration's mark beside it — {@link #readableCell}'s job plus the icon.
     *
     * <h3>The same picture as the class list, from the same function</h3>
     *
     * <p>{@link VisibilityMark#of} draws it, which is the whole point: an icon built here from the
     * verdict's WORDS would be a second reading of the declaration, and the two panels would drift the
     * way a copied enforcing list once drifted from the list it copied. The shape says what was
     * declared, the colour says whether the measurement agrees — and both are decided over there.
     *
     * <p><b>The value itself is not coloured</b>, for the class list's reason. 49,667 is a RECORD of
     * what the server answered; painting it red would assert that the measurement is wrong, when what
     * disagrees is the measurement and the declaration. The MARK carries the colour because the mark
     * IS the comparison.
     *
     * <p>The tooltip is the row's own verdict sentence rather than the Mark's. They say the same thing,
     * but the row's is the sentence already in the next column, and one wording per row is the
     * difference between a tooltip that explains the icon and a second opinion about it.
     */
    private TableCell<String[], String> iconCell(Result result) {
        Tooltip tooltip = new Tooltip();
        tooltip.setWrapText(true);
        tooltip.setMaxWidth(520);
        return new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                String[] row = getTableRow() == null ? null : getTableRow().getItem();
                SweptMark swept = row == null ? null : result.icons().get(row);
                if (empty || swept == null) {
                    setGraphic(null);
                } else {
                    // BUILT PER UPDATE, not cached per row. A cell is recycled down the whole table as
                    // it scrolls, and a Node can be in one place at a time — handing cells a shared
                    // glyph is how a column ends up with one icon in it.
                    setGraphic(swept.draw(declaration).glyph());
                    setGraphicTextGap(6);
                }
                String said = row != null && result.verdictColumn() >= 0
                              && result.verdictColumn() < row.length
                              ? row[result.verdictColumn()] : value;
                if (empty || said == null || said.isBlank())
                    setTooltip(null);
                else {
                    tooltip.setText(said);
                    setTooltip(tooltip);
                }
            }
        };
    }

    /** Green for held, red for violated, blue for a verdict nobody could reach. */
    private static javafx.scene.paint.Color markColour(String cell) {
        // CONTAINS, not startsWith, and the worst mark in the cell decides. One cell holds every verdict
        // a probe carries: conversations-for-event has three, so a caller correctly bounded by
        // NEVER_WIDER and over-restricted by EQUAL_WHERE_GRANTED produces "✓ … ✖ …". Keyed on the first
        // mark, that whole cell -- the violation included -- was drawn green, and the row the eye lands
        // on contradicted the red status bar above it.
        if (cell.contains(PROBLEM_MARK))
            return Theme.badMark();
        if (cell.contains(UNJUDGED_MARK))
            return Theme.unjudged();
        if (cell.contains(SUCCESS_MARK))
            return Theme.goodMark();
        return Theme.plain();
    }

    private static String[] rowOf(ScenarioRunner.Outcome outcome) {
        StringBuilder verdicts = new StringBuilder();
        for (Invariant.Verdict verdict : outcome.verdicts()) {
            if (verdicts.length() > 0)
                verdicts.append("   ·   ");
            // describe(), not the enum name: the DETAIL is the point. "14001 <= 59860" is the
            // measurement; "HOLDS NEVER_WIDER" is a label for it, and a column of labels is a column
            // somebody has to take on trust. Its own "ok"/"FAIL"/"??" is swapped for a mark the eye
            // finds without reading, and the colour is applied by the cell -- see markColour.
            String written = verdict.describe().strip();
            String mark = switch (verdict.outcome()) {
                case HOLDS -> SUCCESS_MARK;
                case VIOLATED -> PROBLEM_MARK;
                case NOT_EVALUATED -> UNJUDGED_MARK;
            };
            verdicts.append(mark).append(' ')
                    .append(written.replaceFirst("^(ok|FAIL|\\?\\?)\\s*", ""));
        }
        return new String[]{
            outcome.step().probe().name(),
            // The baseline says so HERE rather than only in the verdict's detail: it is the row every
            // other row is measured against, and the "?" beside it is explained by being one.
            outcome.step().callerLabel() + (outcome.step().baseline() ? "  (baseline)" : ""),
            outcome.status().name() + (outcome.note() == null ? "" : ": " + outcome.note()),
            outcome.count() == null ? "" : String.valueOf(outcome.count()),
            outcome.status() == ScenarioRunner.Status.SKIPPED ? "" : String.valueOf(outcome.millis()),
            verdicts.toString()};
    }

    /**
     * What Rerun does: where the answer lands, and who asks it.
     *
     * <h3>Why these two are preferences and Pin is not</h3>
     *
     * <p>Pin is a decision about ONE result, taken with it in front of you, which is why it is a toggle
     * on the bar. These are decisions about how the button behaves every time — the sort you make once,
     * from how you work. Nothing here depends on what is on screen.
     *
     * <p><b>Both default to off, and both defaults are the ones that cannot surprise.</b> A repeat that
     * lands on the result it repeats is one answer, not two, and anything worth keeping beside its
     * repeat can be pinned — which says so out loud. A repeat that asks as the caller that produced it
     * is what the word means; turning it on makes the button do the other useful thing, which is to put
     * the same question to somebody else, and that is the comparison this window is for. Both are
     * wanted. Only one can be the default.
     *
     * <p>Turning the second ON also stops Rerun ever being refused: nothing is then needed from the
     * session that produced the tab, so {@link #syncRerun} is told to look again as it flips.
     */
    private javafx.scene.Node buildRerunSetting() {
        // Read from the FIELDS, which start() filled from the file before anything was built -- not
        // from the file again here, which is what let the two disagree.
        CheckBox newTab = new CheckBox("Rerun opens a new tab");
        newTab.setSelected(rerunOpensNewTab);
        newTab.selectedProperty().addListener((o, was, is) -> {
            rerunOpensNewTab = is;
            layout.saveRerunOpensNewTab(is);
        });

        CheckBox currentSession = new CheckBox("Rerun uses the current session");
        currentSession.setSelected(rerunUsesCurrentSession);
        rerunNote = new Label(rerunDescription());
        rerunNote.setWrapText(true);
        rerunNote.setMinHeight(Region.USE_PREF_SIZE);

        // ONE listener, not one per thing that has to follow: the field, the file, the button's rule,
        // its tooltip and this note are five consequences of a single flip, and splitting them is how
        // a sixth gets added next to four of them.
        currentSession.selectedProperty().addListener((o, was, is) -> {
            rerunUsesCurrentSession = is;
            layout.saveRerunUsesCurrentSession(is);
            // The button's rule just changed in both directions: a tab whose caller has gone becomes
            // repeatable, and stops being so again when this goes back off.
            syncRerun();
            describeRerun();
            rerunNote.setText(rerunDescription());
        });

        VBox box = new VBox(6, new Label("Rerun"), newTab, currentSession, rerunNote);
        box.setMinWidth(0);
        return box;
    }

    /** Kept so the note under the Rerun settings can be re-worded when the mode changes. */
    private Label rerunNote;

    /**
     * What the Settings view says Rerun will do — the consequence, not the setting.
     *
     * <p>Static and toolkit-free for the reason {@link #anonymousRowsDescription} is: these are words
     * about whether a result can be trusted to be the same question, and being wrong about that matters
     * more than being wrong about a colour.
     */
    static String rerunDescription(boolean usesCurrentSession) {
        return usesCurrentSession
            ? "Rerun asks as the caller selected in the picker, with the statement and the values the"
              + " result was produced with. The same question put to somebody else — never refused,"
              + " and the strip above each result says which caller answered it."
            : "Rerun repeats exactly: the same statement, the same values, and the session that"
              + " produced the result, with the picker moved to that caller. It is disabled when that"
              + " session is no longer available, rather than quietly asking as somebody else.";
    }

    private String rerunDescription() {
        return rerunDescription(rerunUsesCurrentSession);
    }

    /** Re-words the Rerun button's tooltip for the mode it is in. */
    private void describeRerun() {
        rerun.setTooltip(new Tooltip(rerunDescription()));
    }

    /** Re-applies every colour this window decides in Java rather than in CSS. */
    /**
     * Every muted label, re-stated in the theme that is current now.
     *
     * <p>Its own method so a check can ask it without building the whole window — the list has been
     * missed twice (the sweep's findings, then the write panel's note), and both times the only thing
     * that would have caught it was asking every label at once.
     */
    private void restyleMutedLabels() {
        // EVERY muted label, including the sweep panel's and the census note's. A style string is baked
        // in at the moment it is built, so a label styled with Theme.muted() during a LIGHT startup kept
        // #555555 when the window went dark -- 1.42:1 on #3c3f41, measured off a screenshot, where the
        // same words in light mode are fine. Nothing is wrong with the colour; it was the other theme's.
        for (Label quiet : new Label[]{settingsNote, anonymousRowsState, rememberedState, caretPosition,
                                       rerunNote, scenarioNotes, probeNotes,
                                       censusNote, censusLegend, censusMarksFor, sweepNote,
                                       sweepAgainst, sweepDeclaredNote,
                                       writeNote, writeRefusal, historyNote, savedNote,
                                       classHistoryNote, classSavedNote,
                                       // Built during a LIGHT startup like the rest: without this the
                                       // panel's caller line kept #555555 on #3c3f41 -- 1.42:1,
                                       // measured off a screenshot, the same number this comment was
                                       // written for the first time.
                                       //
                                       // endpointsNote LEFT THIS LIST on 2026-12-15. Every other label
                                       // here is a line under a control, where quiet is right: the eye
                                       // is on the control and the note is there if wanted. That one is
                                       // the entire content of the About tab -- somebody who opened it
                                       // is reading nothing else -- and muted ink on a page of prose is
                                       // just a page that is hard to read. Reported from the window.
                                       // It takes the plain ink through .readable-prose instead.
                                       endpointsCaller, endpointsCount})
            if (quiet != null)
                quiet.setStyle("-fx-text-fill: " + Theme.muted() + ";");
    }

    private void restyleChrome() {
        restyleResultBar();
        restyleToolBar();
        styleTools();
        if (caveat != null)
            caveat.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        restyleMutedLabels();
        // EVERY list whose cells read Theme at RENDER time, not just the class one. Their styles are
        // decided per cell, so rows already on screen keep the old theme's colours until something
        // re-renders them -- and the sweep panel's findings are the worst case, because a finding left
        // in light-theme red on a dark background is the one thing in this window hardest to see. The
        // comment in the sweepDeclared cell factory promised this and only `classes` was listed.
        // historyList among them: its cells read Theme.muted() and Theme.serverFrame() when they are
        // drawn, so rows already on screen keep the previous theme's colours -- and a staging green
        // left at the light theme's value on a dark panel is a row saying the wrong thing quietly.
        for (ListView<?> painted : new ListView<?>[]{classes, sweepDiff, sweepDeclared, historyList,
                                                     savedList, classHistoryList, classSavedList,
                                                     endpointChecks})
            if (painted != null)
                painted.refresh();
        // THE ENDPOINT TABLE TOO, for exactly the same reason its cells are written the way they are:
        // the operation's name and the word "write" are coloured at render time, so rows already on
        // screen keep the previous theme's ink until something re-runs the cell. It is a TableView
        // rather than a ListView and so cannot ride in the array above -- which is the whole of why
        // this is two statements and not one.
        if (endpointList != null)
            endpointList.refresh();
        // AND THE DRILL-DOWN UNDER IT, which is not a cell at all: it is a VBox of labels built once
        // per selection, each with the theme's quiet ink baked into a style string. Nothing redraws it
        // on a flip, so it is rebuilt -- from the same selection, so the pane does not move.
        if (endpointDetail != null)
            showEndpointDetail(endpointList == null ? null
                               : endpointList.getSelectionModel().getSelectedItem());
        // A refusal already on screen keeps the colours it was drawn in, so it is re-stated here --
        // otherwise the one red thing in the window stays light-theme red on a dark bar.
        styleStatus();
        // LAST: it re-states the caret line's ink, which restyleMutedLabels above has just set to the
        // value that does not survive the wash.
        styleServerMark();
    }

    /**
     * Frames the pad in the colour of the server a statement would be sent to, and names it.
     *
     * <p><b>Three channels for one fact</b>, because the fact is which database a write lands in:
     * the frame's colour, the frame's THICKNESS (production draws thicker, which survives any colour
     * vision), and the word in the label (which survives a monochrome screen). Red and green is the
     * worst available axis for a safety distinction, a red-green deficiency being the common one; the
     * colours are chosen to differ in brightness too, and {@link Theme#serverFrame} measures it.
     *
     * <p>Read from the EDITOR's text, not from {@code getValue()}: the box is editable, and a host
     * being typed has not become the value yet. A mark that lagged a keystroke behind would be at its
     * most wrong at exactly the moment somebody is changing which server they are pointed at.
     *
     * <p>Called from {@link #showCaller()}, which already runs on both the value and the editor text,
     * and from {@link #restyleChrome()}, because every colour here is read at paint time.
     */
    private void styleServerMark() {
        if (serverLabel == null)
            return;
        ServerEnvironment environment = ServerEnvironment.of(serverBox.getEditor().getText());
        String colour = Theme.serverFrame(environment);
        if (serverPanel != null)
            serverPanel.setStyle("-fx-background-color: " + Theme.serverPanel(environment) + ";");
        // The one muted thing standing ON the wash. Re-stated here rather than in restyleMutedLabels,
        // which cannot know which server the pad points at; styleServerMark runs after it.
        if (caretPosition != null)
            caretPosition.setStyle("-fx-text-fill: " + Theme.mutedOnServerPanel() + ";");
        if (serverBand != null) {
            double width = Theme.serverFrameWidth(environment);
            serverBand.setStyle("-fx-background-color: " + colour + "; -fx-background-radius: 3;");
            // The band IS the padding: the editor sits inside it, so the colour shows as a margin all
            // round and nowhere else. Production's wider band is the channel that survives a reader who
            // cannot tell the two colours apart; the few pixels the editor gives up for it are the
            // cheapest thing in this window.
            serverBand.setPadding(new Insets(width));
        }
        serverLabel.setText(environment == ServerEnvironment.UNKNOWN ? "server" : environment.label());
        // The word takes the frame's colour only when there IS one. On UNKNOWN the frame is the ordinary
        // hairline, and a label painted hairline-grey would be the least readable thing in the row.
        serverLabel.setStyle(environment == ServerEnvironment.UNKNOWN ? ""
            : "-fx-text-fill: " + colour + "; -fx-font-weight: bold;");
        // AND EVERY TAB'S EDIT STRIP, which is the other place in this window where the server is the
        // whole question. The pad says where a statement would RUN; a strip says where these waiting
        // changes would LAND, and they are the same server.
        styleEditStrips();
    }

    /** A hairline so the bar reads as a bar under the rows rather than a stray button floating below them. */
    private void restyleResultBar() {
        resultBar.setStyle("-fx-border-color: " + Theme.hairline() + "; -fx-border-width: 1 0 0 0;");
        styleResultToggles();
    }

    /**
     * Paints the result bar's stand-alone toggles so that pressed and unpressed are told apart, and
     * hands the three joined segments to {@link #styleShapeChoice}.
     *
     * <p>Modena derives a pressed ToggleButton from {@code -fx-base}, which in the dark theme lands
     * within a few percent of the bar behind it: Raw, Statement and Pin sat side by side saying nothing
     * about which was on. It is the tool bar's failure again — where a chosen tool looked exactly like
     * an unchosen one — and it gets the tool bar's answer, {@link #styleTools}.
     *
     * <p><b>Only the pressed state is painted.</b> The tool bar can afford to state a background on all
     * five of its buttons because they stand alone in a column; these three sit beside Copy and Rerun,
     * and three flat toggles next to two ordinary buttons reads as a bar that failed to load rather
     * than as a bar with nothing switched on. Unpressed, they keep Modena's chrome — and with it
     * Modena's focus ring, which only a stated background takes away. Pressed, the ring is drawn here,
     * for the reason styleTools gives: a bar you cannot see your way around with the keyboard is worse
     * than one that looks slightly busier.
     */
    private void styleResultToggles() {
        styleShapeChoice();
        for (ToggleButton toggle : new ToggleButton[]{showStatement, pin, dqlRuntime}) {
            if (toggle == null)   // called from restyleChrome, which runs while the bar is being built
                continue;
            if (!toggle.isSelected()) {
                toggle.setStyle("");
                continue;
            }
            // THE RING IS A BACKGROUND LAYER, not a border, and that is the whole of this branch.
            // A border takes part in layout: a 2px one added on focus made the button 4px taller, and
            // since clicking a toggle also focuses it, pressing any of the three grew the button and
            // pushed the status bar down with it. Backgrounds are painted, never measured, so two
            // layers -- the ring at inset 0, the fill at inset 2 -- draw the same ring and move
            // nothing. It is also what Modena itself does, which is why stating a background took its
            // ring away in the first place.
            String fill = Theme.toolSelected(), ink = "; -fx-text-fill: " + Theme.toolSelectedInk() + ";";
            toggle.setStyle(toggle.isFocused()
                ? "-fx-background-color: " + Theme.focusRing() + ", " + fill
                  + "; -fx-background-insets: 0, 2; -fx-background-radius: 4, 3" + ink
                : "-fx-background-color: " + fill + "; -fx-background-insets: 0;"
                  + " -fx-background-radius: 4" + ink);
        }
    }

    /**
     * Joins the three segments into one control.
     *
     * <p>NO {@link javafx.scene.control.ToggleGroup}. A group lets a click on the chosen member
     * deselect it, which here would mean clicking "Table" while on Table to arrive at no shape at all.
     * Selection is not the operator's to set directly in any case: it follows what is actually on
     * screen, which {@link #syncShapes} decides and re-asserts after every click — including the click
     * that asked for something this answer cannot give.
     */
    private HBox buildShapeChoice() {
        HBox joined = new HBox();
        joined.setAlignment(Pos.CENTER_LEFT);
        // The padding is the border's thickness, so the segments sit INSIDE the ring styleShapeChoice
        // paints rather than over it.
        joined.setPadding(new Insets(1));
        treeShape.setGraphic(Icons.listTree(14, treeInk));
        tableShape.setGraphic(Icons.table(14, tableInk));
        for (ToggleButton segment : new ToggleButton[]{treeShape, tableShape}) {
            segment.setGraphicTextGap(5);
            if (!joined.getChildren().isEmpty())
                joined.getChildren().add(segmentDivider());
            joined.getChildren().add(segment);
        }
        return joined;
    }

    /**
     * A hairline between two segments.
     *
     * <p>Without them the unchosen segments have no edges and the control reads as one wide button
     * with a lit patch in it. The divider is what says these are three places you can be.
     */
    private Region segmentDivider() {
        Region line = new Region();
        line.setMinWidth(1);
        line.setPrefWidth(1);
        line.setMaxWidth(1);
        line.setMaxHeight(Double.MAX_VALUE);
        return line;
    }

    /**
     * Paints the segmented control: a ring around the three, a fill under the chosen one.
     *
     * <p>The ring is why this is separate from {@link #styleResultToggles}. Those toggles stand alone
     * beside Copy and Rerun and keep Modena's chrome when they are off; these have to read as ONE
     * control, which means the border belongs to the group and not to its members — three bordered
     * buttons touching each other is a row of buttons, not a segmented control.
     */
    private void styleShapeChoice() {
        if (shapeChoice == null)   // called from restyleChrome, which runs while the bar is being built
            return;
        shapeChoice.setStyle("-fx-background-color: " + Theme.hairline() + ", "
                             + Theme.toolBarBackground()
                             + "; -fx-background-insets: 0, 1; -fx-background-radius: 5, 4;");
        styleSegment(treeShape, treeInk, "3 0 0 3");
        styleSegment(tableShape, tableInk, "0 3 3 0");
        for (javafx.scene.Node child : shapeChoice.getChildren())
            if (!(child instanceof ToggleButton))
                child.setStyle("-fx-background-color: " + Theme.hairline() + ";");
    }

    /**
     * One segment: rounded only on the end it is at, filled only when it is the shape on screen.
     *
     * <p>The focus ring is a background LAYER rather than a border for the reason {@link
     * #styleResultToggles} gives at length — a border takes part in layout, so drawing one on focus
     * grew the button and pushed the status bar down with it.
     */
    private void styleSegment(ToggleButton segment,
                              javafx.beans.property.ObjectProperty<javafx.scene.paint.Color> ink,
                              String corners) {
        boolean on = segment.isSelected();
        String fill = on ? Theme.toolSelected() : "transparent";
        String style = segment.isFocused()
            ? "-fx-background-color: " + Theme.focusRing() + ", " + fill + "; -fx-background-insets: 0, 2;"
              + " -fx-background-radius: " + corners + ", " + corners + ";"
            : "-fx-background-color: " + fill + "; -fx-background-insets: 0;"
              + " -fx-background-radius: " + corners + ";";
        segment.setStyle(on ? style + " -fx-text-fill: " + Theme.toolSelectedInk() + ";" : style);
        // The GLYPH follows the words. See the ink fields for what goes wrong when it does not.
        ink.set(on ? javafx.scene.paint.Color.web(Theme.toolSelectedInk()) : Theme.INK.get());
    }

    /**
     * The tool bar's own shade and a hairline, so it reads as a frame around the window rather than as
     * the first column of whatever is beside it.
     */
    private void restyleToolBar() {
        if (toolBar != null)
            toolBar.setStyle("-fx-background-color: " + Theme.toolBarBackground()
                             + "; -fx-border-color: " + Theme.hairline() + "; -fx-border-width: 0 1 0 0;");
        // THE GROUPING IS DRAWN, SO IT HAS TO BE REDRAWN. A divider left at the other theme's shade is
        // invisible against this one's background, and an invisible divider is not a subtle divider --
        // it is three groups presented as one list.
        for (javafx.scene.layout.Region line : railDividers)
            line.setStyle("-fx-background-color: " + Theme.railDivider() + ";");
    }

    /**
     * What a tool button does: open its view, or put the panel away if that view is already open.
     *
     * <p>Clicking the tool whose view you are looking at closes the panel, which is what an IDE does and
     * what the single-tool version did when there was nothing to switch to. Clicking the OTHER tool
     * switches to it and opens the panel if it was closed -- never closes it, because the click plainly
     * asked for that view.
     */
    private void chooseTool(SplitPane root, SplitPane answerSplit, String tool) {
        boolean showing = root.getItems().contains(panelHolder);
        if (showing && openPanel.equals(tool)) {
            setBrowserShowing(root, panelHolder, answerSplit, layout, false);
            return;
        }
        openPanel = tool;
        layout.savePanel(tool);
        // Opening the write panel re-asks which slots hold a session. The other way round -- sign in
        // while it is already open -- is covered where the sign-in completes; between them, the list
        // is never older than the moment it is looked at.
        if (PANEL_WRITE.equals(tool) || PANEL_WRITE_SWEEP.equals(tool))
            refreshWriteCallers();
        panelHolder.setCenter(panelFor(tool));
        if (showing)
            syncTools(true);
        else
            setBrowserShowing(root, panelHolder, answerSplit, layout, true);
    }

    /**
     * Puts the two buttons and the panel's title in step with what is actually on screen.
     *
     * <p>setSelected does not fire onAction -- only a click does -- so this cannot loop back into the
     * handler that called it.
     */
    private void syncTools(boolean showing) {
        // Named, not a pair of booleans. With two tools "not settings" meant domain, and a third would
        // silently have been domain as well -- a tool bar whose whole job is saying which view you are
        // looking at cannot afford a default that is also an answer.
        domainTool.setSelected(showing && PANEL_DOMAIN.equals(openPanel));
        // Lit for EITHER tab: one button now stands for both halves of the Scope view.
        probesTool.setSelected(showing
            && (PANEL_PROBES.equals(openPanel) || PANEL_WRITE.equals(openPanel)));
        sweepTool.setSelected(showing
            && (PANEL_SWEEP.equals(openPanel) || PANEL_WRITE_SWEEP.equals(openPanel)));
        historyTool.setSelected(showing && PANEL_HISTORY.equals(openPanel));
        savedTool.setSelected(showing && PANEL_SAVED.equals(openPanel));
        endpointsTool.setSelected(showing && PANEL_ENDPOINTS.equals(openPanel));
        routesTool.setSelected(showing && PANEL_ROUTES.equals(openPanel));
        settingsTool.setSelected(showing && PANEL_SETTINGS.equals(openPanel));
        domainTool.setTooltip(new Tooltip(domainTool.isSelected()
            ? "Hide the Domain panel" : "Show the Domain panel"));
        probesTool.setTooltip(new Tooltip(probesTool.isSelected()
            ? "Hide the scope probes" : "Show the scope probes: what a caller may read, and may write"));
        sweepTool.setTooltip(new Tooltip(sweepTool.isSelected()
            ? "Hide the sweep"
            : "Show the sweep: every root in the model — read, and write"));
        historyTool.setTooltip(new Tooltip(historyTool.isSelected()
            ? "Hide the history"
            : "Show what has been run: the statements, who ran them and against which server"));
        savedTool.setTooltip(new Tooltip(savedTool.isSelected()
            ? "Hide the favourites"
            : "Show the statements you kept: the ones no cap and no Clear history will take"));
        endpointsTool.setTooltip(new Tooltip(endpointsTool.isSelected()
            ? "Hide the bus endpoints"
            : "Show the bus endpoints: the server calls this tool may make, which no statement can"));
        routesTool.setTooltip(new Tooltip(routesTool.isSelected()
            ? "Hide the HTTP routes"
            : "Show the HTTP routes: the other door into this server, which this tool cannot knock on"));
        settingsTool.setTooltip(new Tooltip(settingsTool.isSelected() ? "Hide Settings" : "Show Settings"));
        styleTools();
        panelTitle.setText(titleOfPanel(openPanel));
    }

    private static final String PANEL_DOMAIN = "domain", PANEL_PROBES = "probes",
                                PANEL_SETTINGS = "settings", PANEL_SWEEP = "sweep",
                                PANEL_WRITE = "write", PANEL_WRITE_SWEEP = "write-sweep",
                                PANEL_HISTORY = "history", PANEL_SAVED = "saved",
                                PANEL_ENDPOINTS = "endpoints", PANEL_ROUTES = "routes";

    /**
     * Which of the Scope view's two tabs is the open one — one of {@link #PANEL_PROBES} or
     * {@link #PANEL_WRITE}, and never anything else.
     *
     * <p>Kept apart from {@code openPanel}, which is whatever view is on screen and is the Sweep or the
     * Domain half the time. The rail's one Scope button needs to know which tab it would be closing
     * even while the operator is looking at something else entirely.
     */
    private String openScopeTab = PANEL_PROBES;

    /** The same, for the Sweep view: one of {@link #PANEL_SWEEP} or {@link #PANEL_WRITE_SWEEP}. */
    private String openSweepTab = PANEL_SWEEP;

    /**
     * The Scope view: the same question asked of reads and of writes.
     *
     * <p><b>An eye and a pen, and the pair is the point.</b> The Read tab sends counts; the Write tab
     * attempts REAL WRITES against whatever server is configured. They sit a few pixels apart now,
     * where before they were separate tools on the rail and no thoughtless click could land on the
     * wrong one. Each glyph says which half it is -- the first attempt put a conical flask on Write
     * alone, which is this window's ANALYZE mark and said nothing about writing. The write run's own
     * confirmation is still the gate; these only stop the two reading as the same thing.
     */
    private javafx.scene.control.TabPane buildScopeTabs() {
        javafx.scene.control.Tab read = new javafx.scene.control.Tab("Read", probesPanel);
        javafx.scene.control.Tab write = new javafx.scene.control.Tab("Write", writePanel);
        read.setGraphic(Icons.eye(14));
        write.setGraphic(Icons.penLine(14));
        read.setClosable(false);
        write.setClosable(false);
        read.setUserData(PANEL_PROBES);
        write.setUserData(PANEL_WRITE);
        javafx.scene.control.TabPane tabs = new javafx.scene.control.TabPane(read, write);
        tabs.setTabClosingPolicy(javafx.scene.control.TabPane.TabClosingPolicy.UNAVAILABLE);
        return tabs;
    }

    /**
     * The Sweep view: the whole model measured, for reads and for writes.
     *
     * <p>The Write tab is the one button in this window that really does attempt a write against every
     * class the model has. It is built with the same furniture as its neighbour on purpose — and
     * guarded by things the Read tab has no need of: a host refusal, a confirmation naming the
     * statement count, and a rollback demonstration that must succeed before a single step is sent.
     */
    private javafx.scene.control.TabPane buildSweepTabs() {
        javafx.scene.control.Tab read = new javafx.scene.control.Tab("Read", sweepPanel);
        javafx.scene.control.Tab write = new javafx.scene.control.Tab("Write", writeSweepPanel);
        read.setGraphic(Icons.eye(14));
        write.setGraphic(Icons.penLine(14));
        read.setClosable(false);
        write.setClosable(false);
        read.setUserData(PANEL_SWEEP);
        write.setUserData(PANEL_WRITE_SWEEP);
        javafx.scene.control.TabPane tabs = new javafx.scene.control.TabPane(read, write);
        tabs.setTabClosingPolicy(javafx.scene.control.TabPane.TabClosingPolicy.UNAVAILABLE);
        return tabs;
    }

    /**
     * Everything this caller may write, asked of every class in the model.
     *
     * <p>What makes this different from every other panel here: it WRITES. One update per class, each
     * sent with a companion that cannot succeed, so the server aborts the transaction and nothing is
     * left behind. That is a claim about the server's batch handling, and the panel does not take it
     * on trust — {@link RollbackProof} demonstrates it for real before the first step, and a run that
     * cannot demonstrate it does not happen.
     */
    private javafx.scene.layout.VBox buildWriteSweepPanel() {
        Label title = new Label("Everything this caller may write — asked, not assumed");
        title.getStyleClass().add("panel-title");
        Label note = new Label("One update per class, sent with a companion that cannot succeed: the"
            + " server authorizes the batch, runs the write, then aborts the transaction, so nothing"
            + " is left behind. Rollback is DEMONSTRATED first against a real row — if it cannot be,"
            + " this does not run. Every refusal is recorded in the server's own logs.");
        note.setWrapText(true);
        note.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        Label callerLabel = new Label("Run as");
        HBox callerRow = new HBox(8, callerLabel, writeSweepCaller);
        callerRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        HBox.setHgrow(writeSweepCaller, Priority.ALWAYS);
        writeSweepCaller.setMaxWidth(Double.MAX_VALUE);
        writeSweepCaller.valueProperty().addListener((o, was, is) -> syncWriteSweepPanel());
        // THE COST BEFORE THE CLICK, not in the confirmation alone. The plan is arithmetic over the
        // model and needs no server, so there is no reason to make somebody open a dialog to learn
        // how many statements they are about to send.
        writeSweepPlan.setWrapText(true);
        writeSweepPlan.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        writeSweepRun.setText(WriteRunConfirmation.runLabel("the write sweep"));
        writeSweepRun.setOnAction(event -> runWriteSweep());
        writeSweepRun.setDefaultButton(false);
        writeSweepRefusal.setWrapText(true);
        writeSweepRefusal.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        writeSweepProgress.setWrapText(true);
        writeSweepProgress.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        // The read sweep's bar, and its two hard-won lines. Full width, because the value of the thing
        // is the proportion it draws. And a MINIMUM HEIGHT, which is not belt and braces: a VBox short
        // of room shrinks its children towards their minimum, a Control's minimum is zero, and this
        // panel is routinely short of room because the findings list below grows. Next door that laid
        // the bar out at 324 x 0 -- present, visible, managed, drawing nothing -- and every assertion
        // about it passed; a screenshot is what caught it.
        writeSweepBar.setMaxWidth(Double.MAX_VALUE);
        writeSweepBar.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        // DETERMINATE from rest, for the reason the read sweep's is: this panel has already said "307
        // steps" before anybody presses anything, so a barber's pole would be throwing away a number it
        // has worked out and shown. It sits at zero through the connection and the rollback proof --
        // honestly, since no step has been sent -- and the line under it says which of those is going on.
        showWriteSweepBar(false);
        writeSweepResults.setPrefHeight(220);
        writeSweepResults.setPlaceholder(new Label("Nothing to look at. Every step is in the result"
            + " tab; this lists only what wants reading."));
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(10, title, note, callerRow,
            writeSweepPlan, writeSweepRun, writeSweepRefusal, writeSweepBar, writeSweepProgress,
            writeSweepResults);
        box.setPadding(new javafx.geometry.Insets(12));
        return box;
    }

    /**
     * Follows the operator from one tab to the other: the title, what is remembered, and the sessions
     * the write side offers.
     *
     * <p>Wired after the saved layout has been restored, because selecting a tab IS a change of panel
     * here -- registered earlier, restoring "write" would have saved "write" back over itself and, worse,
     * asked the server for its sessions before the window was on screen.
     */
    private void followScopeTab() {
        scopeTabs.getSelectionModel().selectedItemProperty().addListener((o, was, is) -> {
            if (is == null)
                return;
            openScopeTab = String.valueOf(is.getUserData());
            openPanel = openScopeTab;
            layout.savePanel(openPanel);
            // The same re-ask the write tool used to do on opening: which slots hold a session is only
            // ever as old as the moment it is looked at.
            if (PANEL_WRITE.equals(openPanel))
                refreshWriteCallers();
            panelTitle.setText(titleOfPanel(openPanel));
        });
    }

    /** One measured step per row, beside the shapes' own grid and read the same way. */
    static final String[] WRITE_SWEEP_COLUMNS = {"step", "caller", "outcome", "what it means", "ms"};

    /** Which of {@link #WRITE_SWEEP_COLUMNS} carries the mark, found by name so reordering cannot lie. */
    static final int WRITE_SWEEP_VERDICT_COLUMN = List.of(WRITE_SWEEP_COLUMNS).indexOf("what it means");

    /**
     * The steps this sweep would send, as arithmetic over the model — no server, no session.
     *
     * <p>Shown in the panel rather than only in the confirmation, because the cost of a run is not a
     * thing somebody should have to open a dialog to learn.
     */
    /**
     * Puts the bar on screen at zero, or takes it away entirely.
     *
     * <p>Taken AWAY rather than left full at the end, as the read sweep's is. A finished bar sitting at
     * 100% is the one state a progress bar cannot describe: it is indistinguishable from a run still
     * going that happens to be nearly done. The verdict in the status bar already says what the run came
     * to, and nothing on screen should have to be read twice to find out whether it is live.
     *
     * <p>Unmanaged as well as invisible, or it would hold its own height open for the life of the
     * window and leave a blank strip under the button whenever nothing is running.
     */
    private void showWriteSweepBar(boolean showing) {
        writeSweepBar.setVisible(showing);
        writeSweepBar.setManaged(showing);
    }

    private List<WriteSweep.Step> writeSweepPlan(java.util.Map<String, String> declined) {
        return WriteSweep.planFor(allClasses, declined);
    }

    /**
     * What the Write sweep tab says about itself before anything runs: the cost, and why it cannot run
     * if it cannot.
     */
    private void syncWriteSweepPanel() {
        String slot = writeSweepCaller.getValue();
        List<SessionCache.Entry> callers = writeCallersToRun(slot);
        SessionCache.Entry first = callers.isEmpty() ? null : callers.get(0);
        // ONE CALLER, SAID OUT LOUD, AND SAID FIRST. The shapes offer "every signed-in caller" and run
        // ten writes per caller; this plans three hundred, and a run that quietly measured the first of
        // several would be the picker naming one thing while the rows said another -- which this window
        // has already done once, and what it names here is who three hundred writes are attributed to.
        //
        // Before the session refusal, not after it: "every signed-in caller" is not a slot, so asking
        // whether it holds a session produces "the 'every signed-in caller' slot holds no session",
        // which is true of a thing that does not exist and tells the reader to go and sign it in.
        java.util.Map<String, String> declined = new java.util.LinkedHashMap<>();
        List<WriteSweep.Step> plan = writeSweepPlan(declined);
        String refusal = EVERY_CALLER.equals(slot)
            ? "Pick a single caller. The shapes can be asked of everyone at once because there are ten"
              + " of them; a sweep is " + plan.size() + " steps, and what it reports is true of ONE"
              + " caller."
            : writeRefusalFor(slot, callers);
        // THE HOST, BEFORE THE CLICK. hostRefusal is what keeps this off a server it must never write
        // to, and a reader deserves to see that now rather than after choosing to run.
        if (refusal == null && first != null)
            refusal = WriteSweep.hostRefusal(writeServer(first));
        if (refusal == null && (scenarioRunning || sweepRunning))
            refusal = "Another run is in flight. One at a time: they sign in on the same connection,"
                    + " and a write answered as the other run's caller would be recorded as this"
                    + " caller's.";
        writeSweepPlan.setText(plan.isEmpty()
            ? "No step could be built from this model, so there is nothing to ask."
            : plan.size() + " steps over " + allClasses.size() + " classes — "
              + WriteSweep.statementCount(plan.size()) + " statements, one write per step and one"
              + " companion meant to undo it"
              + (declined.isEmpty() ? "."
                 : ", and " + declined.size() + " steps with no probe (a class with no column of the"
                   + " kind that verb needs)."));
        writeSweepRun.setDisable(refusal != null || plan.isEmpty());
        writeSweepRefusal.setText(refusal == null ? "" : refusal);
    }

    /**
     * The write sweep: every class in the model asked what this caller may do to it.
     *
     * <p>Four things stand between the click and the first statement, and none of them is decoration.
     * The HOST must be one this may write to. The caller must be named and hold a live session, since
     * what this reports is true of one caller only. The operator must confirm a count of real
     * statements. And rollback must be DEMONSTRATED — the whole method rests on a poisoned companion
     * aborting the transaction, and if that has stopped working every step would commit.
     */
    private void runWriteSweep() {
        String slot = writeSweepCaller.getValue();
        List<SessionCache.Entry> callers = writeCallersToRun(slot);
        // EVERY_CALLER is refused here as well as in the panel: the button is disabled for it, and a
        // disabled button is a thing that can go stale, not a guarantee.
        if (callers.isEmpty() || EVERY_CALLER.equals(slot)
            || writeRefusalFor(slot, callers) != null) {
            syncWriteSweepPanel();
            return;
        }
        SessionCache.Entry entry = callers.get(0);
        String server = writeServer(entry);
        String hostProblem = WriteSweep.hostRefusal(server);
        if (hostProblem != null) {
            writeSweepRefusal.setText(hostProblem);
            return;
        }
        List<WriteSweep.Step> plan = writeSweepPlan(null);
        if (plan.isEmpty()) {
            syncWriteSweepPanel();
            return;
        }
        String question = WriteRunConfirmation.question(slot, entry.username(), server,
            "the write sweep — " + plan.size() + " steps over " + allClasses.size() + " classes, one"
            + " write each", WriteSweep.statementCount(plan.size()));
        javafx.scene.control.Alert ask = new javafx.scene.control.Alert(
            javafx.scene.control.Alert.AlertType.CONFIRMATION, question,
            javafx.scene.control.ButtonType.CANCEL, javafx.scene.control.ButtonType.OK);
        ask.setHeaderText("This writes to every class in the model, on a real server");
        ask.getDialogPane().setMinWidth(560);
        ask.initOwner(writeSweepRun.getScene() == null ? null : writeSweepRun.getScene().getWindow());
        if (ask.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL)
                != javafx.scene.control.ButtonType.OK)
            return;
        if (scenarioRunning || sweepRunning) {
            syncWriteSweepPanel();
            return;
        }
        takeRunMutex(true);
        writeSweepRun.setDisable(true);
        writeSweepResults.getItems().clear();
        writeSweepBar.setProgress(0);
        showWriteSweepBar(true);
        writeSweepProgress.setText("Connecting to " + server + "…");
        ResultView view = targetView(false);
        view.statement = "write-sweep — every class in the model asked what " + entry.username()
            + " may write, each step sent with a companion that cannot succeed\n\n"
            + askedOn(server, null)
            + "\n\nRollback is demonstrated against a real row before the first step; nothing is"
            + " left behind.";
        view.statementIsExecutable = false;
        view.origin = ResultOrigin.NONE;
        view.originLive = false;
        view.showStatement(showStatement.isSelected());
        running(view, "write-sweep", "running…", "Demonstrating rollback…");
        ServerEndpoint where = ServerEndpoint.parse(entry.server());
        long timeout = timeoutMillis;
        List<DomainClass> classes = List.copyOf(allClasses);
        Thread worker = new Thread(() -> {
            List<String[]> rows = new java.util.ArrayList<>();
            List<String> findings = new java.util.ArrayList<>();
            String verdict;
            try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(where, timeout)) {
                // Forgotten first, as every other run here does: a restore landing on top of another
                // caller's session is how one run gets answered as the other.
                CallerSession.forgetInheritedSession();
                String audience = CallerSession.restore(entry, timeout).confirmAudience();
                if (audience != null)
                    throw new IllegalStateException(audience);
                DqlRunner reader = new DqlRunner(KbsDataSource.ID, timeout);
                DqlSubmitRunner writer = new DqlSubmitRunner(KbsDataSource.ID, timeout);
                WriteSweepRunner runner = new WriteSweepRunner(
                    (probeStatement, probeParameters, companionStatement, companionParameters) ->
                        writer.runBatch(List.of(
                            new WriteBatch.Pending(probeStatement, probeStatement, probeParameters, -1),
                            new WriteBatch.Pending(companionStatement, companionStatement,
                                                   companionParameters, -1))));
                RollbackProof.Reader proofReader = writeSweepReader(reader);
                java.util.Map<String, Integer> firstRow = new java.util.LinkedHashMap<>();
                // THE SAME LIST TWICE, and that is correct only while this window sweeps everything.
                // The second argument is the WHOLE model, which the self-test's preference order is
                // resolved against: narrowing it is how the CLI's --only Person once emptied the
                // preference and wrote into a person's row. Give this panel a filter and the second
                // argument must stay the unfiltered list.
                WriteSweepRunner.SelfTestResult proof = RollbackProof.demonstrate(
                    classes, classes, proofReader, runner, firstRow,
                    attempt -> Platform.runLater(() ->
                        writeSweepProgress.setText("Demonstrating rollback: " + attempt + "…")));
                findings.add((proof.sweepMayRun() ? SUCCESS_MARK : PROBLEM_MARK) + " rollback: "
                             + proof.detail());
                if (!proof.sweepMayRun()) {
                    // NOT A FAILURE OF THE SWEEP, A REFUSAL TO START ONE. Without this demonstration
                    // every step that the server authorizes might be a row left behind.
                    verdict = "✖ The sweep did not run: rollback was not demonstrated, so a step that"
                            + " was authorized might have been a row left behind.";
                } else {
                    int sent = 0;
                    List<WriteSweep.Answer> answers = new java.util.ArrayList<>();
                    for (WriteSweep.Step step : plan) {
                        Integer id = RollbackProof.rowIdOf(step.entity(), proofReader, firstRow);
                        // sweepProbe, not probeFor: an insert needs no row to aim at, and deciding that
                        // here rather than there is how the window and the CLI came to disagree once.
                        WriteProbe probe = WriteProbeFactory.sweepProbe(
                            RollbackProof.classOf(classes, step.entity()), step, id);
                        if (probe == null) {
                            String why = "No row of " + step.entity() + " this caller can see, so"
                                       + " there was nothing to aim at.";
                            answers.add(new WriteSweep.Answer(step, null, why));
                            rows.add(new String[]{step.toString(), entry.username(), "no row",
                                UNJUDGED_MARK + " " + why, ""});
                            continue;
                        }
                        long startedAt = System.nanoTime();
                        WriteVerdict answer = runner.ask(probe);
                        long tookMillis = (System.nanoTime() - startedAt) / 1_000_000L;
                        answers.add(new WriteSweep.Answer(step, answer, null));
                        rows.add(new String[]{step.toString(), entry.username(),
                            answer.outcome().name().toLowerCase(),
                            writeSweepVerdictOf(answer), String.valueOf(tookMillis)});
                        if (answer.outcome() == WriteVerdict.Outcome.COMMITTED
                            || answer.allowed())
                            findings.add(writeSweepVerdictOf(answer) + "   " + step
                                         + "   — " + firstLineOf(answer.detail()));
                        int done = ++sent;
                        // The denominator is the PLAN's size, not the rows written so far: a run that
                        // stops early must leave the bar short of the end, because that is what happened.
                        Platform.runLater(() -> {
                            writeSweepBar.setProgress(done / (double) plan.size());
                            writeSweepProgress.setText(
                                "Sent " + done + " of " + plan.size() + " as " + entry.username() + "…");
                        });
                        if (answer.mustStop()) {
                            findings.add(PROBLEM_MARK + " the sweep stopped here: " + answer.detail());
                            break;
                        }
                    }
                    verdict = (WriteSweep.mustStop(answers) ? "✖ " : "")
                            + WriteSweep.summarise(answers);
                }
            } catch (Exception e) {
                verdict = "✖ The sweep could not finish: " + e.getMessage();
            }
            String said = verdict;
            String tally = rows.size() + (rows.size() == 1 ? " step" : " steps");
            Platform.runLater(() -> {
                show(view, new Result(WRITE_SWEEP_COLUMNS, rows, tally, WRITE_SWEEP_VERDICT_COLUMN));
                settled(view, "write-sweep", tally);
                writeSweepResults.getItems().setAll(findings);
                showWriteSweepBar(false);
                writeSweepProgress.setText("");
                status.setText(said);
                styleStatus();
                takeRunMutex(false);
            });
        });
        worker.setDaemon(true);
        worker.start();
    }

    /** The two reads {@link RollbackProof} needs, over this window's own runner. */
    private static RollbackProof.Reader writeSweepReader(DqlRunner reader) {
        return new RollbackProof.Reader() {
            @Override
            public Integer firstId(String entity) {
                try {
                    DqlResult answer = reader.run("select id from " + entity + " order by id limit 1",
                                                  new Object[0]);
                    if (answer.rowCount() > 0 && answer.value(0, 0) != null)
                        return Integer.valueOf(String.valueOf(answer.value(0, 0)));
                } catch (RuntimeException refused) {
                    // A read this caller is refused, and an empty table, are the same answer here:
                    // nothing to aim at. Told apart in the row's note, not by failing the run.
                }
                return null;
            }

            @Override
            public String readBack(String entity, String column, int id) {
                DqlResult answer = reader.run("select " + column + " from " + entity + " where id="
                                              + id, new Object[0]);
                return answer.rowCount() == 0 ? null : String.valueOf(answer.value(0, 0));
            }
        };
    }

    /**
     * One swept step's verdict, in the words the cell colours itself from.
     *
     * <p>A sweep has no declared expectation to compare against — that is what the SHAPES are for, and
     * why these two panels are not one. An allowed write here is a READING, not a pass: {@code Event}
     * and {@code Organization} are written by things that are supposed to write them. So the only
     * marks this earns are for a commit, which is an alarm, and for a refusal, which is the ordinary
     * answer. Everything else is reported as what it is.
     */
    static String writeSweepVerdictOf(WriteVerdict answer) {
        if (answer == null)
            return UNJUDGED_MARK + " not asked";
        if (answer.outcome() == WriteVerdict.Outcome.COMMITTED)
            return PROBLEM_MARK + " COMMITTED — the companion did not fail and the row is still there";
        if (answer.allowed())
            return UNJUDGED_MARK + " allowed — a reading, not a verdict: nothing here declares whether"
                 + " this caller SHOULD be able to write it";
        return SUCCESS_MARK + " refused";
    }

    /**
     * The Sweep view's twin of {@link #followScopeTab}.
     *
     * <p>Arriving on the Write tab re-asks which slots hold a session, as the Scope view's does. It
     * does NOT start anything: this tab's run is the one that writes, and a tab click is not consent.
     */
    private void followSweepTab() {
        sweepTabs.getSelectionModel().selectedItemProperty().addListener((o, was, is) -> {
            if (is == null)
                return;
            openSweepTab = String.valueOf(is.getUserData());
            openPanel = openSweepTab;
            layout.savePanel(openPanel);
            if (PANEL_WRITE_SWEEP.equals(openPanel))
                refreshWriteCallers();
            panelTitle.setText(titleOfPanel(openPanel));
        });
    }

    /** Which view a remembered panel name means — anything unrecognised falls back to the domain. */
    private javafx.scene.Node panelFor(String tool) {
        if (PANEL_SETTINGS.equals(tool))
            return settingsPanel;
        if (PANEL_HISTORY.equals(tool)) {
            // RE-READ on every open. Another window of this tool writes the same file, and a list that
            // only ever grew from this window's own runs would quietly disagree with what is on disk.
            // The favourites first, because the stars on these rows are drawn from them.
            refreshSaved();
            refreshHistory();
            return historyPanel;
        }
        if (PANEL_SAVED.equals(tool)) {
            refreshSaved();
            return savedPanel;
        }
        if (PANEL_ROUTES.equals(tool)) {
            // READ ONCE, not on every press. Until 2026-12-14 this re-read on each open, because the
            // catalogue was a document in the checkout and could change under a window left open for
            // an afternoon. It is a resource of this module now: the bytes are fixed when the tool is
            // built, so reading them again would be ceremony implying a freshness the tool does not
            // have. What replaces it is saying so on screen, not pretending otherwise.
            if (routes.isEmpty() && routesProblem == null)
                readRoutes();
            showRouteList();
            return routesPanel;
        }
        if (PANEL_ENDPOINTS.equals(tool)) {
            // RE-ASKED ON EVERY OPEN, like the write panel's slots: what a check expects depends on
            // which KIND of caller the window is, and the picker above can have moved since the panel
            // was last looked at.
            showEndpointCaller();
            return endpointsPanel;
        }
        if (PANEL_PROBES.equals(tool) || PANEL_WRITE.equals(tool)) {
            openScopeTab = tool;
            for (javafx.scene.control.Tab tab : scopeTabs.getTabs())
                if (tool.equals(tab.getUserData()))
                    scopeTabs.getSelectionModel().select(tab);
            return scopeTabs;
        }
        if (PANEL_SWEEP.equals(tool) || PANEL_WRITE_SWEEP.equals(tool)) {
            openSweepTab = tool;
            for (javafx.scene.control.Tab tab : sweepTabs.getTabs())
                if (tool.equals(tab.getUserData()))
                    sweepTabs.getSelectionModel().select(tab);
            return sweepTabs;
        }
        return domainPanel;
    }

    /**
     * What this build says about one class for the caller in the selector — the ONE computation the
     * padlock and the filter both read.
     *
     * <p>Separate methods would be two answers to one question, and they would diverge the first time
     * either changed: a list filtered to "readable" whose rows then drew shut padlocks is not a bug
     * anybody would catch by looking, because each half looks right on its own.
     */
    private VisibilityMark.Mark classMark(DomainClass item) {
        return classMarkFor(item.getName(), chosenCaller());
    }

    /**
     * The same mark, for a caller named rather than chosen.
     *
     * <p>The panel asks about the caller in its own selector, which is a WHAT-IF; the editor asks
     * about the one at the top of the window, which is who a statement will actually run as. They
     * usually agree -- the selector follows the session picker -- and the whole point of being able
     * to ask separately is the times they do not.
     */
    private VisibilityMark.Mark classMarkFor(String className, String caller) {
        SweepCensus.Answer answer = census.get(keyFor(className, caller));
        return VisibilityMark.of(declaration, className, caller,
                                 censusArmFor(caller, answer), answer);
    }

    /**
     * Whether the caller a statement will RUN as may not read a class — what paints its name red in
     * the editor.
     *
     * <p>The SESSION picker and not the census selector, decided deliberately: the editor's red is a
     * prediction about pressing Run, and a red keyed to a what-if would be telling somebody their
     * statement will be refused when it will not. While nobody has moved the census selector by hand
     * the two are the same answer anyway.
     *
     * <p>Only SHUT is red. A class nothing has judged, or one no declaration covers, keeps its
     * ordinary colour: this window's standing rule is that an unmeasured thing is not reported as a
     * finding, and a red name is a finding.
     */
    private boolean refusedToTheRunningCaller(String className) {
        return refusedToCaller(className, runningCallerName());
    }

    /** The picker's caller, or null for the anonymous one, which is what the marks are keyed by. */
    private String runningCallerName() {
        Caller running = slotPicker.getValue();
        return running == null || running.anonymous() ? null : running.name();
    }

    /**
     * The same question asked about a NAMED caller.
     *
     * <p>Split out because a result tab's statement must be judged against the caller that filled it,
     * not against whoever the picker happens to show now. The pad asks about the picker because the
     * pad is about to run; a tab has already run, and by somebody who may since have been swapped.
     */
    private boolean refusedToCaller(String className, String caller) {
        VisibilityMark.Mark mark = classMarkFor(className, caller);
        return mark != null && mark.access() == VisibilityMark.Access.SHUT;
    }

    /**
     * Whether a class survives the "only readable" box.
     *
     * <h3>A filter may hide the uninteresting, never the anomalous</h3>
     *
     * <p>Two kinds of row are kept whatever the box says. A row that DISAGREES with the declaration is
     * the finding this panel paints a whole row for — a class declared shut that a sweep read, or
     * declared open that a server refused — and hiding one because it is inconveniently shut would make
     * the list lie by omission. A row NOTHING judges is the other: {@code UNDECLARED} is documented as
     * the one finding a sweep refuses on, and it is not an answer of "no".
     *
     * <p>So what the box actually removes is {@code SHUT} and {@code NOT_JUDGED} — the rows that are
     * simply not this caller's business.
     */
    private boolean survivesReadableFilter(DomainClass item) {
        VisibilityMark.Mark mark = classMark(item);
        if (mark.disagrees() || mark.access() == VisibilityMark.Access.UNDECLARED)
            return true;
        if (mark.access() == VisibilityMark.Access.OPEN)
            return true;
        // A MUTED SHUT IS "UNKNOWN", NOT "NO", and the difference is the whole reason the padlock has
        // two inks. With no sweep answer for this pair the panel has no arm to judge by, so
        // expectedAccess falls to SHUT by default and the mark is drawn muted with NOT_JUDGED standing.
        // Reading that default as a refusal is what made this filter report ZERO readable classes for
        // a caller nobody had swept — every row hidden on the strength of an answer nobody had given.
        //
        // So nothing unjudged is hidden. For a swept caller that costs almost nothing, because a sweep
        // records an answer per root; for an unswept one the list simply does not narrow, and the
        // header's count says so. Useless and honest beats narrow and wrong.
        return mark.standing() == VisibilityMark.Standing.NOT_JUDGED;
    }

    /**
     * Rebuilds the class list from BOTH inputs, and says in the header how much it is hiding.
     *
     * <p>The count is not decoration. A narrowed list looks exactly like a small model, and this panel's
     * own caveat is about what absence means in it — so while anything is filtered the header reads
     * "n of 109" rather than a bare total.
     */
    /**
     * Shows a class in the list above, whatever the filters currently hide.
     *
     * <p>Reached by clicking the class a foreign key points at. The arrow in the field table already
     * names it; following it by hand means reading the name, scrolling to the box, typing it, and
     * finding it is not there because a tick two inches away is hiding it.
     *
     * <p><b>It clears what hides the target, and says which.</b> A filter undone silently is worse
     * than one that refuses: the list would be showing more than the box above it claims, and the next
     * class somebody looks for would be found or not for reasons they cannot see. So the status line
     * names each control it touched -- and it touches the fewest it can, trying the text box first and
     * reaching for the tick only if the class is still not there.
     *
     * @return what happened, for the status line, or null when the model has no such class
     */
    private String showClassNamed(String name) {
        DomainClass target = classNamed(name);
        if (target == null)
            return null;
        List<String> cleared = new java.util.ArrayList<>();
        if (!classes.getItems().contains(target) && classFilter != null
            && !classFilter.getText().isBlank()) {
            classFilter.setText("");            // its listener re-runs the filter
            cleared.add("the class filter");
        }
        if (!classes.getItems().contains(target) && onlyReadable.isSelected()) {
            // LAST, and only if the text box was not enough. This tick is a statement about what the
            // operator wants to see rather than a search they left behind, so it is the more
            // surprising of the two to find undone.
            onlyReadable.setSelected(false);
            cleared.add("“Only readable”");
        }
        classes.getSelectionModel().select(target);
        classes.scrollTo(target);
        return cleared.isEmpty() ? "✔ " + name + "."
               : "✔ " + name + " — " + String.join(" and ", cleared)
                 + (cleared.size() == 1 ? " was cleared to show it." : " were cleared to show it.");
    }

    private void applyClassFilter() {
        if (allClasses.isEmpty() || classFilter == null)
            return;
        String typed = classFilter.getText();
        String wanted = typed == null ? "" : typed.trim().toLowerCase();
        boolean readableOnly = onlyReadable != null && onlyReadable.isSelected();
        List<DomainClass> shown = allClasses.stream()
            .filter(c -> wanted.isEmpty() || c.getName().toLowerCase().contains(wanted))
            .filter(c -> !readableOnly || survivesReadableFilter(c))
            .toList();
        // ONLY WHEN THE MEMBERSHIP ACTUALLY CHANGED, and keeping the selection when it does. setAll
        // drops the selected item, the class list's selection is what fills the field table, so an
        // unconditional repopulate here would knock somebody off the class they were reading every
        // time a census reloaded underneath them.
        if (!classes.getItems().equals(shown)) {
            DomainClass selected = classes.getSelectionModel().getSelectedItem();
            classes.getItems().setAll(shown);
            if (selected != null && shown.contains(selected))
                classes.getSelectionModel().select(selected);
        }
        domainTitle = shown.size() == allClasses.size()
            ? "Domain · " + allClasses.size() + " classes"
            : "Domain · " + shown.size() + " of " + allClasses.size() + " classes";
        panelTitle.setText(titleOfPanel(openPanel));
    }

    /**
     * What has been run: one row per execution, newest first.
     *
     * <h3>Why a row is an EXECUTION and not a statement</h3>
     *
     * <p>Running the same text twice makes two rows, because who ran it, when, and against which
     * server are part of what is being recorded. Folding them together -- as the server box's own
     * most-recently-used list does with hostnames -- would answer "have I ever run this" while
     * destroying the answer to "what did I run against production yesterday", which is the question
     * this panel exists for.
     *
     * <h3>Each row says which kind of server it ran against</h3>
     *
     * <p>Not in the asked-for list, and added because Rerun makes it load-bearing. A history that
     * does not say where a statement came from invites repeating a production query while pointed at
     * staging, or the reverse; the row carries its environment in the same colours the pad wears, and
     * Rerun refuses outright when the row belongs to another server.
     */
    /**
     * One of the window's two statement lists, as the pieces that differ between them.
     *
     * <p>The History and the Favourites are the same panel over different files: the same rows, the
     * same cell, the same filter, the same two modes, the same Clear. What differs is the file, the
     * word for it, whether its rows carry the star that puts them in the OTHER list, and whether a cap
     * forgets for you. Two copies of this would have to be kept in step by hand, and the parts most
     * worth sharing are the careful ones -- Clear counting the file rather than the list, the note
     * naming what the mode is hiding.
     *
     * @param savable whether rows carry the star. Only the History's do: the Favourites are already
     *                favourites, and a star there would have to mean un-save, which is what the bin
     *                already means
     * @param capped  whether the window's limit forgets rows for you. The Favourites are kept until
     *                somebody removes them -- which is the point of them, and the reason they are a
     *                decision about retention rather than a free feature
     */
    /**
     * One list of statements and the controls around it.
     *
     * <p>{@code filter}, {@code reads} and {@code writes} are null for the two lists inside the domain
     * browser: the class selected there IS the filter, and the mode is the window's one setting rather
     * than a third pair of buttons claiming to be it. {@code about} supplies the class those two narrow
     * to, and is null for the panels that show everything.
     */
    private record Rows(StatementHistory store, ListView<StatementHistory.Entry> list, Label note,
                        TextField filter, ToggleButton reads, ToggleButton writes,
                        boolean savable, boolean capped, String what,
                        java.util.function.Supplier<String> about,
                        javafx.scene.control.TabPane servers) {
    }

    /**
     * The two statement lists, built as a pair.
     *
     * <p>Together rather than one each, because they are not independent: a History row's star is
     * drawn from what the Favourites hold, so a window with one of them built and not the other has a
     * panel that cannot answer its own question.
     */
    private void buildStatementPanels() {
        historyRows = new Rows(statementHistory, historyList, historyNote, historyFilter,
                               historyReads, historyWrites, true, true, "history", null, historyServerTabs);
        savedRows = new Rows(savedStatements, savedList, savedNote, savedFilter,
                             savedReads, savedWrites, false, false, "favourites", null, savedServerTabs);
        // The same two files, narrowed to the class the browser has selected. No filter box and no
        // mode buttons: the class is the filter, and the mode is the window's, set in the panels above.
        classHistoryRows = new Rows(statementHistory, classHistoryList, classHistoryNote, null,
                                    null, null, true, true, "history", this::browsedClass, null);
        classSavedRows = new Rows(savedStatements, classSavedList, classSavedNote, null,
                                  null, null, false, false, "favourites", this::browsedClass, null);
        historyPanel = buildStatementPanel(historyRows);
        savedPanel = buildStatementPanel(savedRows);
        classSavedPanel = buildStatementPanel(classSavedRows);
        classHistoryPanel = buildStatementPanel(classHistoryRows);
    }

    /** Builds either of the two statement panels. */
    private javafx.scene.Node buildStatementPanel(Rows r) {
        r.note().setWrapText(true);
        r.note().setMinHeight(Region.USE_PREF_SIZE);
        r.list().setMinWidth(0);
        r.list().setCellFactory(list -> new StatementCell(r));
        VBox.setVgrow(r.list(), Priority.ALWAYS);

        if (r.about() != null) {
            // THE LIST AND ITS NOTE, nothing else. A filter box inside a pane a third of the window
            // wide would be a second way to narrow a list the class has already narrowed, and a Clear
            // button here would empty the whole file from a view showing one class's worth of it --
            // the same lie the filtered Clear above has to spell out, with less room to spell it in.
            VBox narrow = new VBox(6, r.list(), r.note());
            narrow.setPadding(new Insets(6));
            narrow.setMinWidth(0);
            return narrow;
        }


        Button clearAll = new Button(r.capped() ? "Clear history" : "Clear favourites");
        clearAll.setGraphic(Icons.trash(14));
        clearAll.setGraphicTextGap(6);
        clearAll.setOnAction(e -> {
            // RE-READ FIRST. The panel is filled when it opens and after this window's own runs, never
            // when another window writes the file -- so a panel opened on an empty list made the
            // file's only deletion path do nothing, silently, while rows sat on disk. The count in the
            // question would understate what goes, too.
            refreshRows(r);
            // THE FILE'S COUNT, not the list's. The list shows what survived the mode and the filter,
            // and a confirmation reading "forget all 2" in front of a button that deletes 97 would be
            // the one lie this dialog cannot afford -- it is the only irreversible thing in the panel.
            int kept = r.store().load().size();
            int hidden = kept - r.list().getItems().size();
            // THE SERVER TAB IS A THIRD THING HIDING ROWS, and the one worth naming: this deletes the
            // file, so Clear pressed on the staging tab takes the production rows with it. A dialog
            // that listed only the mode and the filter would be inviting exactly that surprise, and
            // this is the only button in the panel that nothing undoes.
            long elsewhere = r.servers() == null ? 0 : r.store().load().stream()
                .filter(row -> ServerEnvironment.of(row.server()) != selectedEnvironment(r)).count();
            if (kept == 0) {
                status.setText("The " + r.what() + " is empty — there is nothing to clear.");
                return;
            }
            // ASKED, unlike a single row. The whole list goes at once, nothing restores it, and the
            // values in it are the only record of what was bound to those questions.
            javafx.scene.control.Alert confirm = new javafx.scene.control.Alert(
                javafx.scene.control.Alert.AlertType.CONFIRMATION,
                "Forget all " + kept + " statement" + (kept == 1 ? "" : "s") + " in the " + r.what()
                + (r.capped() ? ", along with the values bound to them?" : "?")
                + (hidden > 0 ? "\n\nThat includes " + hidden + " this panel is not showing"
                                + (elsewhere > 0
                                   ? ", " + elsewhere + " of them on another server." : ".") : "")
                + "\n\nThis deletes the file. It cannot be undone.",
                javafx.scene.control.ButtonType.CANCEL, javafx.scene.control.ButtonType.OK);
            confirm.setHeaderText(r.capped() ? "Clear the whole history" : "Clear every favourite");
            confirm.setOnShowing(e2 -> Theme.applyOnce(confirm.getDialogPane().getScene()));
            if (confirm.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL)
                != javafx.scene.control.ButtonType.OK)
                return;
            r.store().clear();
            afterChange(r);
            status.setText("✔ The " + r.what() + " was cleared, and its file deleted.");
        });

        // TWO MODES, NEVER BOTH. A single "show reads only" tick has an unticked state that means
        // "show everything", which puts the writes back AMONG the reads -- and a mixed list is what
        // makes a mis-click possible in the first place, since every row here carries a button that
        // repeats it with the values it was run with. For an update or a delete that is a second
        // execution one click away. With two exclusive modes whatever is on screen is all of one kind,
        // so a mis-click can be the wrong row but never the wrong KIND of row.
        javafx.scene.control.ToggleGroup mode = new javafx.scene.control.ToggleGroup();
        r.reads().setToggleGroup(mode);
        r.writes().setToggleGroup(mode);
        r.writes().setTooltip(new Tooltip(
            "The statements that CHANGE rows — insert, update, delete.\n\n"
            + "Anything this tool could not read as a select lands here too, deliberately: the"
            + " classifier only calls a statement a read when it says select or with, because"
            + " mistaking a write for a read is the expensive direction of that error."));
        r.reads().setSelected(!layout.statementHistoryShowsWrites());
        r.writes().setSelected(layout.statementHistoryShowsWrites());
        // A ToggleGroup lets the selected one be clicked off, which would leave the panel in neither
        // mode and showing nothing. There is no "neither" here.
        mode.selectedToggleProperty().addListener((o, was, is) -> {
            if (is == null && was != null)
                was.setSelected(true);
            else {
                layout.saveStatementHistoryShowsWrites(r.writes().isSelected());
                refreshRows(r);
                // ONE SETTING, so every list that reads it moves together. The other panel's own pair
                // of buttons is set to match -- two controls for one preference that disagreed on
                // screen would be a bug nobody could explain from what they could see.
                syncModes(r.writes().isSelected());
            }
        });

        r.filter().setPromptText("filter statements…");
        r.filter().setTooltip(new Tooltip(
            "Shows only the statements containing what you type, ignoring case.\n\n"
            + "The STATEMENT TEXT — a class, a field, a literal. Not the caller or the server: those"
            + " are short words that occur inside statements too, and a filter that quietly matched"
            + " both would hide rows for a reason you could not see."));
        // It must give way like everything else in this panel, or the search box becomes the new
        // reason the divider will not travel.
        r.filter().setMinWidth(0);
        HBox.setHgrow(r.filter(), Priority.ALWAYS);
        r.filter().textProperty().addListener((o, was, is) -> refreshRows(r));

        // Same preference as a row: the control keeps its size and the typing room gives way, so a
        // narrow panel never leaves the only button that empties this file half off the edge.
        clearAll.setMinWidth(Region.USE_PREF_SIZE);
        for (ToggleButton fixed : new ToggleButton[] {r.reads(), r.writes()})
            fixed.setMinWidth(Region.USE_PREF_SIZE);
        HBox modes = new HBox(4, r.reads(), r.writes());
        modes.setAlignment(Pos.CENTER_LEFT);
        HBox head = new HBox(8, modes, r.filter(), clearAll);
        head.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(8, head, r.note(), r.list());
        box.setPadding(new Insets(10));
        box.setMinWidth(0);
        return r.servers() == null ? box : inServerTabs(r, box);
    }

    /**
     * Puts one panel behind a row of server tabs.
     *
     * <p>ONE PANEL, MOVED between the tabs, rather than one panel built per tab. The filter you
     * typed and the mode you are in are the same question on either server, so carrying them across
     * is what somebody comparing two servers actually wants; rebuilding would reset them at the
     * moment of comparison. It also means the list, its cell factory and its Clear exist once.
     *
     * <p>JavaFX draws only the selected tab's content, so the node is handed to whichever tab is
     * selected and taken off the one being left.
     */
    private javafx.scene.Node inServerTabs(Rows r, javafx.scene.Node panel) {
        javafx.scene.control.TabPane tabs = r.servers();
        tabs.setTabClosingPolicy(javafx.scene.control.TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.setMinWidth(0);
        tabs.getSelectionModel().selectedItemProperty().addListener((o, was, is) -> {
            if (was != null)
                was.setContent(null);
            if (is != null)
                is.setContent(panel);
            // NOT while syncing: that selection is this rebuild's own, and refreshing from inside a
            // refresh would rebuild the tabs underneath the loop placing them.
            if (!syncingServerTabs)
                refreshRows(r);
        });
        return tabs;
    }

    /** Which kind of server the window is pointed at now. */
    private ServerEnvironment currentEnvironment() {
        return ServerEnvironment.of(serverBox == null ? "" : serverBox.getEditor().getText());
    }

    /** The environment a tab stands for, read from the id rather than the text, which carries a count. */
    private static ServerEnvironment environmentOfTab(javafx.scene.control.Tab tab) {
        String id = tab == null ? null : tab.getId();
        return id == null || !id.startsWith("env-") ? ServerEnvironment.UNKNOWN
             : ServerEnvironment.valueOf(id.substring("env-".length()));
    }

    /** The tab a panel is showing, or the server in the box when it has no tabs yet. */
    private ServerEnvironment selectedEnvironment(Rows r) {
        if (r.servers() == null)
            return currentEnvironment();
        javafx.scene.control.Tab picked = r.servers().getSelectionModel().getSelectedItem();
        return picked == null ? currentEnvironment() : environmentOfTab(picked);
    }

    /**
     * Paints one server tab in that server's own colour.
     *
     * <p>Called again when the theme changes: these colours are {@link Theme#serverFrame}'s, which
     * are picked per theme, and a tab left in the light theme's red over the dark background is the
     * one thing here it would be worst to misread -- the same reason the result tables are refreshed
     * from that listener.
     */
    private static void paintServerTab(javafx.scene.control.Tab tab, Label word,
                                       ServerEnvironment environment) {
        word.setStyle("-fx-text-fill: " + Theme.serverFrame(environment) + "; -fx-font-weight: bold;");
        tab.setTooltip(new Tooltip(environment == ServerEnvironment.PRODUCTION
            ? "Statements run against PRODUCTION. Nothing here is anonymised."
            : "Statements run against " + environmentName(environment) + "."));
    }

    /** Re-paints both panels' tabs after a theme change, without re-reading either file. */
    private void repaintServerTabs() {
        for (javafx.scene.control.TabPane tabs : List.of(historyServerTabs, savedServerTabs))
            for (javafx.scene.control.Tab tab : tabs.getTabs())
                if (tab.getGraphic() instanceof Label word)
                    paintServerTab(tab, word, environmentOfTab(tab));
    }

    /** The word on a tab. UNKNOWN is the blank server box, which "" would label with nothing. */
    private static String environmentName(ServerEnvironment environment) {
        return environment == ServerEnvironment.UNKNOWN ? "no server" : environment.label();
    }

    /**
     * Brings one panel's tabs into line with what its file holds.
     *
     * <p><b>Counted on what the mode and the filter leave</b>, not on the file. A tab reading
     * "PRODUCTION · 4" that opens on an empty list because the mode hides all four would be the same
     * quiet disagreement the note below exists to prevent -- so a tab's number is what clicking it
     * shows, and the numbers across the tabs add up to what the mode and filter left.
     *
     * <p>A tab appears for an environment that has rows, and for the one in the server box even when
     * it has none, so a fresh run always has somewhere to land. An environment with neither loses its
     * tab -- including UNKNOWN, which is how a row written with no server would otherwise become
     * invisible rather than merely unexplained.
     */
    private void syncServerTabs(Rows r, List<StatementHistory.Entry> visible) {
        javafx.scene.control.TabPane tabs = r.servers();
        if (tabs == null)
            return;
        java.util.Map<ServerEnvironment, Integer> counts = new java.util.EnumMap<>(ServerEnvironment.class);
        for (StatementHistory.Entry each : visible)
            counts.merge(ServerEnvironment.of(each.server()), 1, Integer::sum);
        ServerEnvironment here = currentEnvironment(), was = selectedEnvironment(r);
        List<ServerEnvironment> wanted = new ArrayList<>();
        for (ServerEnvironment each : ServerEnvironment.values())
            // A tab for every environment with rows, and for the one in the box so a fresh run has
            // somewhere to land -- but NOT for an empty box. UNKNOWN is not a server anything ran
            // against, and keeping a tab for it stole the selection from the rows that do exist:
            // opening the panel before typing a server showed an empty history, which reads as the
            // window having failed to record anything. Caught by HistoryPanelCheck.
            if (counts.getOrDefault(each, 0) > 0
                || (each == here && here != ServerEnvironment.UNKNOWN))
                wanted.add(each);
        if (wanted.isEmpty())
            wanted.add(here);
        syncingServerTabs = true;
        try {
            tabs.getTabs().removeIf(tab -> !wanted.contains(environmentOfTab(tab)));
            for (int at = 0; at < wanted.size(); at++) {
                ServerEnvironment each = wanted.get(at);
                javafx.scene.control.Tab tab = null;
                for (javafx.scene.control.Tab existing : tabs.getTabs())
                    if (environmentOfTab(existing) == each)
                        tab = existing;
                if (tab == null) {
                    tab = new javafx.scene.control.Tab();
                    tab.setId("env-" + each.name());
                    tabs.getTabs().add(at, tab);
                }
                // THE COLOUR GOES ON A LABEL THIS CODE OWNS, not on the Tab: what a Tab draws its
                // text with belongs to the skin's .tab-label, which an inline style on the Tab does
                // not reach. The word stays underneath it -- capitals on PRODUCTION alone -- because
                // colour is the channel that fails first, on a projector or a colour-blind eye.
                Label word = tab.getGraphic() instanceof Label had ? had : new Label();
                word.setText(tabTitle(environmentName(each), counts.getOrDefault(each, 0)));
                paintServerTab(tab, word, each);
                tab.setGraphic(word);
            }
            ServerEnvironment pick = wanted.contains(was) ? was
                                   : wanted.contains(here) ? here : wanted.get(0);
            for (javafx.scene.control.Tab tab : tabs.getTabs())
                if (environmentOfTab(tab) == pick)
                    tabs.getSelectionModel().select(tab);
        } finally {
            syncingServerTabs = false;
        }
    }

    /** Re-reads the history's file and says how much of it is being kept. */
    private void refreshHistory() {
        refreshRows(historyRows);
    }

    /** Re-reads the favourites' file, and the keys the History's stars are drawn from. */
    private void refreshSaved() {
        stripAnythingPersonalFromFavourites();
        savedKeys.clear();
        for (StatementHistory.Entry each : savedStatements.load())
            savedKeys.add(each.askKey());
        refreshRows(savedRows);
    }

    /**
     * Takes the values and the callers out of favourites kept before they were templates.
     *
     * <p>A short-lived shape wrote them whole. Leaving those rows would keep somebody's id and email
     * indefinitely in the file whose values were dropped for exactly that reason -- and it would do it
     * invisibly, since nothing on screen distinguishes a row kept last week from one kept today. A
     * privacy change that only applies to data arriving after it is not one.
     *
     * <p>Says so when it acts. Rewriting somebody's file underneath them is the right thing here and
     * still not a thing to do silently.
     */
    private void stripAnythingPersonalFromFavourites() {
        List<StatementHistory.Entry> kept = savedStatements.load();
        if (kept.stream().noneMatch(each -> !each.equals(each.asTemplate())))
            return;
        savedStatements.clear();
        // OLDEST FIRST, because record() prepends: walked newest-first the list would come back
        // reversed, and the order of these is the order they were kept in.
        for (int i = kept.size() - 1; i >= 0; i--)
            savedStatements.record(kept.get(i).asTemplate(), StatementHistory.MAX_LIMIT);
        status.setText("✔ Favourites are templates now — the values and callers kept in the older"
                       + " ones have been removed from the file.");
    }

    /**
     * Puts both lists back in step after one of them changed.
     *
     * <p><b>One way back, whichever list made the change.</b> The two are not independent: the
     * History's star is drawn from what the Favourites hold, so clearing a favourite, forgetting one
     * or keeping one all have to reach the other list as well. Three call sites each remembering to
     * do that is three chances for a star to stay lit over a statement nothing keeps any more --
     * which is the one thing this pair of panels must not say, because it is an answer about where
     * somebody's data is.
     */
    private void afterChange(Rows changed) {
        refreshBrowsedClass();
        if (changed != null && changed.capped())
            refreshRows(changed);
        else {
            refreshSaved();          // rebuilds savedKeys AND the favourites list
            historyList.refresh();   // redraws the stars from the rebuilt set
        }
    }

    /** Re-reads one list's file and says what of it is on screen. */
    /**
     * The name of the selected class's primary key field, or null.
     *
     * <p>Asked of the MODEL rather than assumed to be "id". Every class in this model happens to call
     * it that, which is exactly the kind of fact that is true until one does not -- and a table that
     * pinned a field called "id" would quietly pin nothing there, or worse, pin an ordinary field of
     * that name on a class whose key is something else.
     */
    private String idFieldOfBrowsedClass() {
        DomainClass selected = classes.getSelectionModel().getSelectedItem();
        if (selected == null)
            return null;
        try {
            DomainField key = selected.getIdField();
            return key == null ? null : key.getName();
        } catch (RuntimeException noKey) {
            // A class the model holds no key for sorts as it always did.
            return null;
        }
    }

    /** The class the domain browser has selected, or null. */
    private String browsedClass() {
        DomainClass selected = classes.getSelectionModel().getSelectedItem();
        return selected == null ? null : selected.getName();
    }

    /** Every class NAMED in a statement, by the vocabulary that paints the pad. */
    private final java.util.Map<String, java.util.Set<String>> classesNamed = new java.util.HashMap<>();

    /**
     * Whether a statement names a class.
     *
     * <p>Asked of the SAME vocabulary the editor colours with, so what the browser matches is what the
     * pad paints as that name. A word in a literal is not a class span and does not match; nor does a
     * field that happens to be spelled like one.
     *
     * <p><b>Named, not reached.</b> {@code select d.person.firstName from Document d} is about Person
     * by any reasonable reading and does not contain the word, so it will not appear under Person. That
     * is the known limit of this rule rather than an oversight -- resolving a field path to the class
     * it lands on is a different piece of work -- and it is why nothing here says "about": the note and
     * the placeholder both say NAMES, so the list never claims to have looked for what it cannot see.
     */
    private boolean namesClass(StatementHistory.Entry entry, String className) {
        return classesNamed.computeIfAbsent(entry.statement(), text -> {
            java.util.Set<String> named = new java.util.LinkedHashSet<>();
            try {
                dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary words =
                    dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary.of(KbsDataSource.ID);
                // Line by line, as the editor lexes it. A block comment opened on one line and closed
                // on another is read here as ordinary text, so a class named inside one would count --
                // a statement kept with a commented-out join is the only way to meet that, and showing
                // it under a class it mentions is the harmless direction of that error.
                for (String line : text.split("\n", -1))
                    for (dev.webfx.stack.db.query.cli.DqlColouring.Span span
                         : dev.webfx.stack.db.query.cli.DqlColouring.spans(line, words))
                        if (span.kind() == dev.webfx.stack.db.query.cli.DqlColouring.Kind.CLASS)
                            named.add(line.substring(span.start(), span.end()));
            } catch (Exception cannotTell) {
                // A statement this tool cannot lex names nothing it can be sure of. It stays in the
                // panels above, where no class is claimed about it.
            }
            return named;
        }).contains(className);
    }

    /**
     * Refills the browser's two statement tabs for whatever class is selected, counts on the tabs.
     *
     * <p>The COUNT is on the tab because the alternative is clicking both to find out there is
     * nothing: a drill-down that makes you open it to learn it is empty has spent your attention to
     * tell you nothing. It counts what the tab would show -- this mode, this class -- so the number
     * and the list cannot disagree.
     */
    /** True while syncModes is setting the other panel's buttons, so they do not set each other back. */
    private boolean syncingModes;

    /**
     * Puts every mode control on the window's one setting, and refills every list that reads it.
     *
     * <p>Guarded against itself: setting the other pair fires that pair's own listener, which would
     * come straight back here.
     */
    private void syncModes(boolean writes) {
        if (syncingModes)
            return;
        syncingModes = true;
        try {
            for (Rows r : new Rows[]{historyRows, savedRows})
                if (r != null && r.writes() != null && r.writes().isSelected() != writes) {
                    r.writes().setSelected(writes);
                    r.reads().setSelected(!writes);
                    refreshRows(r);
                }
        } finally {
            syncingModes = false;
        }
        refreshBrowsedClass();
    }

    private void refreshBrowsedClass() {
        if (classHistoryRows == null || classSavedRows == null)
            return;
        refreshRows(classSavedRows);
        refreshRows(classHistoryRows);
        if (classSavedTab != null)
            classSavedTab.setText(tabTitle("Favourites", classSavedList.getItems().size()));
        if (classHistoryTab != null)
            classHistoryTab.setText(tabTitle("History", classHistoryList.getItems().size()));
    }

    private String tabTitle(String name, int count) {
        return count == 0 ? name : name + " · " + count;
    }

    private void refreshRows(Rows r) {
        if (r == null || r.note() == null)
            return;
        List<StatementHistory.Entry> entries = r.store().load();
        // THE CLASS FIRST, so every number below is about the class: "3 reads" under Person has to
        // mean three about Person, not three in the file of which some are.
        String about = r.about() == null ? null : r.about().get();
        if (r.about() != null)
            entries = about == null ? List.of()
                : entries.stream().filter(e -> namesClass(e, about)).toList();
        // The window's one setting where there are no buttons for it, so the domain browser hides
        // writes exactly when the History panel does rather than keeping a second opinion.
        boolean writes = r.writes() == null ? layout.statementHistoryShowsWrites()
                                            : r.writes().isSelected();
        String wanted = r.filter() == null || r.filter().getText() == null ? ""
                        : r.filter().getText().trim().toLowerCase();
        // THE WHOLE FILE'S COUNT, taken before the server tab narrows anything. Clear empties the
        // file, and the note below promises as much by this number -- which a per-server count would
        // understate, in front of the one button here that cannot be undone.
        int inFile = entries.size();
        ServerEnvironment picked = selectedEnvironment(r);
        if (r.servers() != null) {
            syncServerTabs(r, entries.stream()
                .filter(e -> onlyReads(e) != writes)
                .filter(e -> wanted.isEmpty() || e.statement().toLowerCase().contains(wanted))
                .toList());
            // RE-READ after the sync, which moves the selection when the tab that was showing has
            // stopped existing -- its server having no rows left that the mode and filter keep.
            picked = selectedEnvironment(r);
            ServerEnvironment on = picked;
            entries = entries.stream().filter(e -> ServerEnvironment.of(e.server()) == on).toList();
        }
        // THE MODE FIRST, then the text. The two modes are separate lists that share a box, so the
        // filter narrows the one you are in and never reaches across into the other.
        List<StatementHistory.Entry> ofMode = entries.stream()
            .filter(e -> onlyReads(e) != writes).toList();
        List<StatementHistory.Entry> shown = wanted.isEmpty() ? ofMode
            : ofMode.stream().filter(e -> e.statement().toLowerCase().contains(wanted)).toList();
        r.list().getItems().setAll(shown);

        String kind = writes ? "write" : "read";
        int elsewhere = entries.size() - ofMode.size();
        // THE OTHER MODE IS NAMED, ALWAYS. Hiding the writes is the point, but a panel that hid them
        // SILENTLY would be a list that quietly disagrees with what was run -- and somebody who
        // cannot find the update they just ran concludes the tool did not record it.
        String andTheRest = elsewhere == 0 ? ""
            : " " + elsewhere + " " + (writes ? "read" : "write") + (elsewhere == 1 ? "" : "s")
              + " " + (elsewhere == 1 ? "is" : "are") + " in the other mode.";
        String ofTheLast = r.capped() ? " of the last " + layout.statementHistoryLimit() : "";
        if (r.about() != null) {
            r.note().setText(about == null ? "Pick a class."
                : entries.isEmpty()
                  ? "Nothing in the " + r.what() + " names " + about + "."
                  : ofMode.size() + " " + kind + (ofMode.size() == 1 ? "" : "s") + " here name "
                    + about + "." + andTheRest);
            r.note().setStyle("-fx-text-fill: " + Theme.muted() + ";");
            // NAMES, and the placeholder says so too. A statement reaching this class through a
            // foreign key -- Document.person.firstName -- never writes the word, so it is not here,
            // and a list that said "about Person" would be claiming to have looked for it.
            r.list().setPlaceholder(new Label(about == null ? "Pick a class."
                : "No " + kind + " here names " + about + "."));
            return;
        }
        r.note().setText(entries.isEmpty()
            // THE TAB IS A REASON A LIST IS EMPTY. "Nothing has been run from this window yet" in
            // front of a file holding rows for another server sends somebody looking for a bug in
            // the recording, which is where this panel's trust in itself goes.
            ? (inFile > 0
               ? "Nothing here ran against " + environmentName(picked) + ". The other server tab"
                 + (r.servers().getTabs().size() > 2 ? "s hold " : " holds ") + inFile
                 + " statement" + (inFile == 1 ? "." : "s.")
               : r.capped()
               ? "The last " + layout.statementHistoryLimit() + " statements are kept, with the values"
                 + " bound to them, in " + r.store().file().getFileName()
                 + " beside this window's other settings."
               : "Statements you keep with the star in the History are listed here as templates —"
                 + " the statement and the server, never the values it was run with, in "
                 + r.store().file().getFileName() + ". Running one asks for its values again."
                 + " Nothing forgets them but you.")
            : wanted.isEmpty()
              ? ofMode.size() + " " + kind + (ofMode.size() == 1 ? "" : "s") + ofTheLast + " kept."
                + andTheRest + " The values bound to each are kept too, so a repeat is a repeat —"
                + " which is why Clear is here, and it removes all " + inFile + "."
              // EVERY NUMBER WHILE FILTERING. A panel showing 2 rows out of 97 with a Clear button
              // over it must say what Clear would reach, or the filter becomes a way to delete 95
              // rows you had forgotten were there.
              : shown.size() + " of " + ofMode.size() + " " + kind + "s shown." + andTheRest
                + " Clear still removes all " + inFile + ", filtered or not.");
        r.note().setStyle("-fx-text-fill: " + Theme.muted() + ";");
        String nothingYet = inFile > 0 ? "Nothing here ran against " + environmentName(picked) + "."
            : r.capped() ? "Nothing has been run from this window yet."
            : "Nothing is kept yet — the star on a History row puts it here.";
        r.list().setPlaceholder(new Label(entries.isEmpty() ? nothingYet
            : wanted.isEmpty() ? "No " + kind + " is kept here." : "No " + kind + " here contains that."));
    }

    /**
     * Writes one execution down.
     *
     * <p><b>When the answer lands, not when the statement is sent.</b> A refusal, a timeout or a
     * statement that never reached the server is not an execution, and a history of ATTEMPTS is a
     * different list from a history of executions -- one whose Rerun button offers to repeat things
     * that cannot be repeated.
     *
     * <p>It still records who ASKED rather than who is selected now, because it reads the origin
     * {@code captureOrigin} took at dispatch. Between sending and answering the operator may have
     * moved the picker, and a row naming the caller they happen to be on would be a lie about whose
     * reach produced that answer -- which is the one lie this window is built to prevent.
     */
    /**
     * What happens when a statement LANDS: the answer, and the record that it was run.
     *
     * <p>A method rather than a block inside the loop, so that the two lines everything else about
     * this window depends on cannot drift out of it. {@code rememberInHistory} reads like tab
     * bookkeeping, and the obvious tidy -- grouping it with where the tab was set up, sixty lines
     * above -- would record statements that failed or were refused, which is exactly what the
     * History is not. Nothing in the suite would object: no check can call the loop, because the
     * first thing it does is send DQL to a real server. Here a check can call this instead.
     *
     * <p>Loop bookkeeping stays outside: whether this was the last of a batch, and the latch the
     * worker waits on, are facts about the batch rather than about the answer.
     */
    private void answered(ResultView view, Bound one, Result result, String ranAs,
                          boolean anonymous, RowsConsent consent) {
        // Front first: the operator may have switched tabs while this ran, and an answer
        // written into one tab under a status line describing another is this window's
        // one unforgivable bug wearing a different hat.
        results.getSelectionModel().select(view.tab);
        // HERE, and not where the tab was set up. A statement that was refused, or that
        // never reached the server, is not something that was run -- and a history of
        // attempts is a different list from a history of executions, with a Rerun
        // button that offers to repeat things which cannot be repeated. The anonymous
        // branch below counts: those rows WERE readable, they are merely not shown.
        rememberInHistory(view);
        // NO RED over an answer. Whatever the declaration predicts, the rows below are
        // what happened, and a prediction drawn over its own refutation is just wrong.
        view.markRefusals(name -> false, (owner, field) -> false);
        // The gate is about ROWS SOMEBODY READ. A write's result is its row count and
        // the statement that produced it -- which the operator has just confirmed on a
        // dialog of its own -- so it carries an outcome of its own and skips this.
        if (anonymous && result.outcome() == null && !result.rows.isEmpty()
            && !allowAnonymousRows(result.rows.size(), consent)) {
            view.clearRows();
            view.showRows();
            copy.setDisable(true);
            settled(view, ranAs, "not shown");
            describe(view, result.rows.size() + " rows were readable with NO session"
                           + " — which is the finding. Run it again to see them.");
        } else {
            view.showRows();
            Result landed = asPreferred(result);
            show(view, landed);
            settled(view, ranAs, result.outcome() != null ? result.outcome()
                    : result.rows.size() + (result.rows.size() == 1 ? " row" : " rows"));
            // The values are echoed because the whole point of this window is that what
            // is on screen says what produced it: a plausible number from $1=1963 looks
            // exactly like a plausible number from $1=1964. Clipped, so one pasted
            // paragraph cannot take the bar.
            // KEPT, not just printed: the toggle rewrites the note and has to put this
            // back after it, or flipping to the raw reading would silently drop the
            // echo of what was bound.
            view.noteSuffix = one.which() + one.boundNote();
            describe(view, landed.note + view.noteSuffix);
        }
    }

    /** What happens when a statement is REFUSED or never reaches the server. The counterpart, and
     * the reason this one is a method too: the difference between the two is the feature. Nothing
     * is recorded here, and the red goes on here and nowhere else. */
    private void refused(ResultView view, Exception e, String ranAs) {
        results.getSelectionModel().select(view.tab);
        view.clearRows();
        view.showRows();
        copy.setDisable(true);
        // RED NOW, because the answer agrees with the prediction. Judged against the
        // caller that filled this tab and not against the picker, which may have moved
        // between sending and failing -- a prediction about the wrong person would be
        // worse than none, in the window built to stop exactly that confusion.
        String refusedFor = view.origin.anonymous() ? null : view.origin.slot();
        view.markRefusals(name -> refusedToCaller(name, refusedFor),
                          (owner, field) -> refusedColumnToCaller(owner, field, refusedFor));
        settled(view, ranAs, "refused");
        describe(view, "✖ " + e.getMessage());
    }

    private void rememberInHistory(ResultView view) {
        if (view == null || view.statement == null || view.statement.isBlank())
            return;
        statementHistory.record(new StatementHistory.Entry(
            System.currentTimeMillis(), view.origin.server(), view.origin.slot(),
            view.origin.username(), view.origin.arm(), view.statement,
            view.typedParameters == null ? List.of() : java.util.Arrays.asList(view.typedParameters)),
            layout.statementHistoryLimit());
        if (historyNote != null && PANEL_HISTORY.equals(openPanel))
            refreshHistory();
    }

    /** Puts a remembered statement back in the pad, after whatever is already there. */
    private void appendToPad(StatementHistory.Entry entry) {
        if (entry == null)
            return;
        // THE PAD'S OWN APPEND, not a setText that rebuilds it. appendStatement exists for this and
        // its javadoc says why the caret must follow: appended below the fold it looks exactly like
        // nothing having happened, and the next thing typed lands wherever the caret was left. setText
        // would also throw away the undo history and the selection, in the control whose whole
        // justification here is that it is the operator's working text.
        statementBox.appendStatement(entry.statement());
        statementBox.requestFocus();
        status.setText("✔ Appended to the pad. Its values were not filled in — running it will ask.");
    }

    /**
     * Runs a remembered statement again, with the values it was run with.
     *
     * <p><b>It refuses across servers.</b> One process talks to one server, so a row recorded against
     * another host cannot be repeated here at all -- and saying so is better than running the same
     * text against a different database and labelling it a repeat, which is the failure this panel
     * would otherwise introduce.
     *
     * <p>Who asks follows the rule the result tabs' own Rerun already follows, rather than a second
     * policy invented here: the picker is moved to the row's caller, and when that caller is gone it
     * is Settings' "repeat as the caller selected now" that decides between asking as somebody else
     * and refusing.
     */
    private void rerunFromHistory(StatementHistory.Entry entry, boolean template) {
        if (entry == null || entry.statement().isBlank())
            return;
        // HELD WHILE ANYTHING IS RUNNING, like every other trigger in this window. setBusy disables
        // the picker for a reason it states: ClientSideStateSession is per PROCESS, so moving the
        // caller mid-run lands between becomeCaller and the read, and gives a count answered as one
        // caller and reported under another's name. This button moves the picker through
        // slotPicker.setValue, which works perfectly well on a DISABLED ComboBox -- so a row clicked
        // during a sweep would re-point the identity underneath it. run.isDisabled() already composes
        // the session-busy flag and the in-flight one.
        if (run.isDisabled()) {
            status.setText("✖ Something is running. A rerun from the history moves the caller, and"
                           + " moving it now would answer what is already in flight as somebody else."
                           + " Wait for it to finish.");
            return;
        }
        ServerEndpoint here = windowServer();
        String mine = here == null ? "" : here.describe();
        // FAILS CLOSED ON EITHER SIDE. The first version made both emptiness tests DISABLE the guard,
        // so a row that never recorded its host, or a window whose server box does not parse, skipped
        // the check and ran -- which is this feature's one safety property failing open in the two
        // states hardest to notice. A row that cannot name its host can never be shown to be a repeat.
        if (entry.server().isEmpty()) {
            status.setText("✖ That row does not say which server it ran against, so it cannot be"
                           + " shown to be a repeat. Append it to the pad and run it deliberately.");
            return;
        }
        if (mine.isEmpty()) {
            status.setText("✖ This window does not name a server that can be read, so there is nothing"
                           + " to compare that row's " + entry.server() + " against. Fix the server"
                           + " above first.");
            return;
        }
        if (!entry.server().equals(mine)) {
            // ASKED, NOT REFUSED (changed December 2026). This used to be a flat no, on the grounds that
            // one window talks to one server. That is still true, and it is still never silent - but
            // the two things an operator most wants from a history are to rehearse on staging what they
            // will run on production, and to replay on staging what production already ran. A blocker
            // that stands in the way of both is answered by copying the text into the pad, which is the
            // same statement on the same server with none of this window's knowledge of where it came
            // from. Better to ask, and to say exactly what will differ.
            if (!elsewhereApproval.test(entry, mine))
                return;
            // NOT A REPEAT, AND IT DOES NOT PRETEND TO BE. The caller a row records belongs to the
            // server it ran against - ResultOrigin.isAvailable compares the server too - so there is no
            // session here that could repeat it as it was, whatever Settings says about substituting
            // one. The dialog names the caller it will run as instead, which is the consent the
            // substitution rule exists to require; what it forbids is doing that QUIETLY.
            //
            // The values are asked for again rather than carried over, and that is the point rather
            // than an omission: the recorded parameters are ids, and an id names one row on one server
            // and a different row on the other. Pressing a button must not send yesterday's production
            // id into a staging statement unseen.
            runAll(List.of(new Chosen(entry.statement(),
                       " · from " + (template ? "favourites" : "history") + ", recorded against "
                       + entry.server() + ", run here as " + callerLabel())),
                   noCarriedValues(entry), rerunOpensNewTab);
            return;
        }
        // A TEMPLATE RUNS AS WHOEVER IS SELECTED NOW, and asks for its values. There is no caller to
        // check it against: a template keeps none, deliberately, so there is also no claim being made
        // that this is a repeat of anything. The tab names the caller that actually ran it, as it does
        // for anything else. The cross-server QUESTION above is asked of a template too -- a probe kept
        // against staging is not a probe you meant to send somewhere else by pressing one button, so it
        // is said out loud before it goes.
        if (template) {
            runAll(List.of(new Chosen(entry.statement(), " · from favourites")),
                   new String[0], rerunOpensNewTab);
            return;
        }
        // THE SAME TEST THE RESULT TABS USE, not a weaker one of this panel's own. Matching the slot
        // NAME was the first version, and a slot is only a name over a session: sign it out and back
        // in as somebody else, or on another arm, and the name still matches while the reach does not.
        // ResultOrigin.isAvailable compares the username AND the arm AND the server, which is why the
        // arm is written down at all.
        boolean sameCaller = callerStillTheSame(entry, mine);
        if (!sameCaller && !rerunUsesCurrentSession) {
            status.setText("✖ " + entry.who() + " is not signed in as they were, so this cannot be"
                           + " repeated as it was. Sign that caller back in, or let Settings repeat"
                           + " it as the caller selected now.");
            return;
        }
        if (sameCaller && !selectHistoryCaller(entry)) {
            status.setText("✖ The picker could not be moved to " + entry.who() + ", so this was not"
                           + " repeated — it would have run as somebody else.");
            return;
        }
        // THE SUBSTITUTION TRAVELS WITH THE RESULT, not in a status line. runAll's own "Running…"
        // overwrites the bar inside this same handler, so a warning left there is never seen at all;
        // carried on the Chosen it reaches noteSuffix and the tab's description, and stays as long as
        // the answer it qualifies -- which is what a substituted caller has to do.
        String asked = sameCaller ? " · from history"
            : " · from history, asked as " + callerLabel() + " rather than " + entry.who();
        runAll(List.of(new Chosen(entry.statement(), asked)),
               entry.parameters().toArray(new String[0]), rerunOpensNewTab);
    }

    /**
     * Whether the session now in that row's slot is the one the row was run as.
     *
     * <p>Built on {@link ResultOrigin#isAvailable}, the same primitive {@link #originStillLive} uses
     * for a result tab, so the two cannot drift into different ideas of what "the same caller" means.
     * Its own javadoc names the hazard this closes: a slot signed out and back in as somebody else
     * holds a live session that would answer a different question, and repeating onto it is the quiet
     * substitution this window exists to prevent.
     */
    private boolean callerStillTheSame(StatementHistory.Entry entry, String windowServer) {
        ResultOrigin origin = entry.slot().isEmpty()
            ? ResultOrigin.visitor(entry.server())
            : new ResultOrigin(false, entry.slot(), entry.username(), entry.arm(), entry.server());
        SessionCache.Entry held = null;
        if (!entry.slot().isEmpty()) {
            try {
                held = new SessionCache(Path.of("conf"))
                    .load(System.currentTimeMillis(), entry.slot());
            } catch (Exception e) {
                return false;   // unreadable means unavailable, as it does for a result tab
            }
        }
        return origin.isAvailable(held, windowServer);
    }

    /**
     * Whether that statement only reads, asked of the compiler the server itself runs.
     *
     * <p>Not a keyword match on the text, with one exception that exists to keep the compiler quiet
     * rather than to decide anything: a {@code call} is recognised by its verb and answered without a
     * parse, because it is not DQL and the parser reports every failure before it throws. Everything
     * else goes to {@link StatementShape}, whose fallback for a statement it cannot parse is
     * deliberately asymmetric: only {@code select} or {@code with} makes something a read, so a
     * half-typed statement, a transaction command and anything strange all land on the careful side of
     * this question rather than in the list whose rows look safe to repeat. The call lands there too,
     * which is where the fallback was already putting it.
     *
     * <p>Memoised, because the filter re-reads the whole history on every keystroke and the verb
     * depends on nothing but the text.
     */
    private boolean onlyReads(StatementHistory.Entry entry) {
        return historyReadness.computeIfAbsent(entry.statement(), text -> {
            // A CALL IS ASKED ABOUT FIRST, because the DQL compiler is not quiet about text it cannot
            // parse: ExpressionParser.parseStatement writes "Error while parsing statement" through
            // Console.error and THEN throws, so the catch below silences the failure without silencing
            // the report of it. A window holding one `call` in its history therefore printed a stack
            // trace on every launch, about a statement that was never meant to be DQL. CallCommand.of
            // is pure string work -- no parse, no log -- so asking it costs nothing per history row.
            // The answer it gives is the one the fallback already gave: a call is not provably a read.
            if (CallCommand.of(text) != null)
                return false;
            try {
                return StatementShape.of(KbsDataSource.ID, text).verb() == StatementShape.Verb.SELECT;
            } catch (Exception cannotTell) {
                return false;   // not provably a read, so it is not in the list that looks safe
            }
        });
    }

    /** Moves the picker to the caller a row was run as, when that caller is still there. */
    private boolean selectHistoryCaller(StatementHistory.Entry entry) {
        refreshSlots();
        for (Caller caller : slotPicker.getItems()) {
            boolean match = entry.slot().isEmpty()
                ? caller.anonymous()
                : caller.kind() == Kind.SLOT && caller.live() && caller.name().equals(entry.slot());
            if (match) {
                slotPicker.setValue(caller);
                return true;
            }
        }
        return false;
    }

    /** One remembered execution: what was run, who ran it and where, and what can be done with it. */
    private final class StatementCell extends javafx.scene.control.ListCell<StatementHistory.Entry> {

        /** Which list this cell is in — its store, and whether its rows carry the star. */
        private final Rows rows;

        private static final java.time.format.DateTimeFormatter WHEN =
            java.time.format.DateTimeFormatter.ofPattern("d MMM HH:mm:ss");

        /**
         * ONE editor per cell, not one per row. A CodeArea is an expensive control and updateItem runs
         * on every scroll; cells are recycled, so this is as many editors as there are rows visible
         * rather than as many as there are rows kept.
         */
        private final DqlEditor statementCode = new DqlEditor(KbsDataSource.ID, "");

        /**
         * BUILT ONCE, like the editor and for the same reason. updateItem runs on every scroll tick,
         * and the first version made two Labels, three Buttons with SVG graphics, three Tooltips and a
         * fresh VBox each time -- and because the new VBox ADOPTED the editor, the CodeArea was
         * removed from the live scene and re-added on every tick, re-running CSS over the whole
         * control. That gave back most of what one-editor-per-cell was buying.
         */
        private final Label where = new Label();
        private final Label who = new Label();
        private final Button again = new Button();
        private final Button keep = new Button();
        private final Button append = new Button();
        private final Button forget = new Button();
        private final VBox row;

        /** The row this cell is showing. The handlers read it, so they can be wired once. */
        private StatementHistory.Entry current;

        private StatementCell(Rows rows) {
            this.rows = rows;
            // The result strip's recipe, for the same reasons it has one: a statement to READ, that
            // cannot be typed into and does not take focus from the list it sits in.
            statementCode.setEditable(false);
            statementCode.setHighlightCurrentParagraph(false);
            statementCode.setFocusTraversable(false);
            // Wrapped and self-measuring, for the reason the strip is: a row whose statement runs off
            // the right edge cannot be told from the one above it, which is the whole job of the list.
            // A very long statement now makes a tall row rather than a hidden one.
            statementCode.setWrapText(true);
            statementCode.setUseContentHeight(true);
            // NO REFUSAL RED here. The editor's red is a prediction about the caller at the pad, and
            // these rows were run by somebody else, possibly on another arm -- a prediction about the
            // wrong person is worse than none.

            again.setGraphic(Icons.rerun(13));
            again.setTooltip(new Tooltip("Run this again, with the values it was run with"));
            again.setOnAction(e -> rerunFromHistory(current, !rows.savable()));
            // THE BUTTON LOOKS THE WAY IT BEHAVES. rerunFromHistory refuses while anything is in
            // flight, and a button that takes the click and then explains itself invites the click.
            again.disableProperty().bind(run.disabledProperty());

            // ONLY IN THE HISTORY. The Favourites are already favourites, so a star there would have
            // to mean un-keep -- which is what their bin already means, with no ambiguity about which
            // of the two a click was.
            keep.setVisible(rows.savable());
            keep.setManaged(rows.savable());
            keep.setOnAction(e -> {
                if (current == null)
                    return;
                // AS A TEMPLATE: the statement and the server, without the values or the caller.
                StatementHistory.Entry template = current.asTemplate();
                boolean kept = savedKeys.contains(template.askKey());
                if (kept)
                    savedStatements.forget(savedStatements.load().stream()
                        .filter(template::isSameAsk).findFirst().orElse(null));
                else if (savedKeys.size() >= StatementHistory.MAX_LIMIT) {
                    // REFUSED, NOT SILENTLY TRADED. record() truncates to the limit, so keeping the
                    // 1001st would drop the oldest -- under a note that says nothing forgets these but
                    // you. A list whose promise is that it does not forget cannot forget quietly at a
                    // number nobody was shown; and the row it would drop is the one somebody kept
                    // longest, which is the likeliest to be the one they would miss.
                    status.setText("✖ The favourites are full at " + StatementHistory.MAX_LIMIT
                                   + ". Nothing was kept, and nothing was dropped — remove one first.");
                    return;
                }
                else
                    // MAX_LIMIT, not the window's history limit. The point of keeping one is that the
                    // history's cap does not reach it; capping the favourites at the same number would
                    // make the two lists forget together, which is what this list exists not to do.
                    savedStatements.record(template, StatementHistory.MAX_LIMIT);
                afterChange(savedRows);
                status.setText(kept ? "✔ No longer kept."
                    : "✔ Kept as a template — the statement, not the values it was run with.");
            });

            append.setGraphic(Icons.code(13));
            append.setTooltip(new Tooltip("Append this to the pad"));
            append.setOnAction(e -> appendToPad(current));

            forget.setGraphic(Icons.trash(13));
            forget.setTooltip(new Tooltip("Forget this one, and the values bound to it"));
            forget.setOnAction(e -> {
                // THE ROW, not its position. forget() re-reads the file, and another window of this
                // tool writes the same one -- so a position taken from a list that has gone stale
                // deletes somebody else's row and leaves this one's values on disk.
                if (current != null && !rows.store().forget(current))
                    status.setText("✖ That row was not in the history any more — nothing was deleted."
                                   + " Something else changed the file; the list has been re-read.");
                afterChange(rows);
            });

            Region slack = new Region();
            HBox.setHgrow(slack, Priority.ALWAYS);
            HBox detail = new HBox(6, where, who, slack, keep, again, append, forget);
            detail.setAlignment(Pos.CENTER_LEFT);
            row = new VBox(2, statementCode, detail);
            row.setMaxWidth(Double.MAX_VALUE);

            // NOTHING IN A ROW MAY DEMAND A WIDTH. A ListView is as wide as its widest cell wants to
            // be, and a cell is as wide as the sum of what its children insist on -- an editor with a
            // skin's idea of a minimum, two labels sized to their text, three buttons. Together they
            // held the panel open at a width the divider then refused to go below, with the statement
            // clipped and the buttons cut off behind a horizontal scrollbar: the panel was wide BECAUSE
            // its contents did not fit, which is backwards. prefWidth(0) on the cell is what stops the
            // list sizing itself to its content; the rest lets the pieces give way in order -- the
            // statement re-wraps, the timestamp ellipsises, the buttons keep their size, since a
            // button you cannot press is not a saving. The domain and field panels do the same.
            setPrefWidth(0);
            row.setMinWidth(0);
            detail.setMinWidth(0);
            statementCode.setMinWidth(0);

            // AND THE ORDER IS STATED, not left to how an HBox happens to distribute a shortfall.
            // The three buttons are pinned at their preferred size and the two labels may go to
            // nothing, so narrowing eats the timestamp -- which you can read from the row above or
            // widen to see -- before it touches a control. Truncated text is still a row you can act
            // on; a Rerun button clipped off the right edge is a row you cannot.
            where.setMinWidth(0);
            who.setMinWidth(0);
            who.setTextOverrun(javafx.scene.control.OverrunStyle.ELLIPSIS);
            for (Button fixed : new Button[] {keep, again, append, forget})
                fixed.setMinWidth(Region.USE_PREF_SIZE);
        }

        @Override
        protected void updateItem(StatementHistory.Entry entry, boolean empty) {
            super.updateItem(entry, empty);
            current = empty ? null : entry;
            if (empty || entry == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            // THE FONT READ HERE, not once in the constructor. The Settings spinner repaints the pad,
            // the probe preview and every result tab; nothing told the cells, so a list could end up
            // showing cells built before the change beside cells built after it.
            statementCode.setFontSize(layout.editorFontSize() - 1);

            // THE EDITOR'S OWN COLOURS, like the result strip and the probe preview. Which class,
            // which hop, which column is exactly what a row has to be recognised by.
            //
            // KEPT WHOLE, with its line breaks. Collapsing it to one line would colour faster and lie:
            // a statement opening with a // comment becomes, on one line, a statement that is ENTIRELY
            // a comment -- every name after it grey, in a panel whose point is the names.
            //
            // ONE model replacement either way. setText already re-asks the decorator for every
            // paragraph, so a refreshColours after it was a second full replacement on the hottest
            // path here; the same text arriving again means a repaint was asked for (a theme flip
            // comes through historyList.refresh()), and THAT is when refreshColours is the one to call.
            String text = entry.statement().strip();
            if (text.equals(statementCode.getText()))
                statementCode.refreshColours();
            else
                statementCode.setText(text);

            if (rows.savable()) {
                // READ FROM THE SET, not from the file. updateItem runs on every scroll tick.
                // THE TEMPLATE'S key, which is what was written. Comparing the row's own key would
                // leave the star dark on the row that had just lit it, every row differing from its
                // template by the very values the template drops.
                boolean kept = savedKeys.contains(entry.asTemplate().askKey());
                keep.setGraphic(Icons.star(13, kept));
                keep.setTooltip(new Tooltip(kept
                    ? "Kept in the Favourites. Click to stop keeping it."
                    : "Keep this statement as a template — its values are not kept"));
            }
            // THE TAB ABOVE ALREADY SAYS IT. Where this list sits behind server tabs every row in
            // it ran against the tab's own server, so the tag was a word that never varied down the
            // whole list -- and the one it repeated was the loudest word on the row.
            //
            // NOT EVERYWHERE, though: the two lists inside the class browser have no tabs of their
            // own, because the class is the question there and tabs inside those tabs would be tabs
            // inside tabs. Those lists DO mix servers, and there this tag is the only thing saying
            // which -- so it stays wherever nothing else is carrying it.
            boolean tabSaysWhere = rows.servers() != null;
            where.setVisible(!tabSaysWhere);
            where.setManaged(!tabSaysWhere);
            if (!tabSaysWhere) {
                where.setText(entry.environment().label().isEmpty()
                              ? entry.server() : entry.environment().label());
                where.setStyle("-fx-text-fill: " + Theme.serverFrame(entry.environment())
                               + "; -fx-font-weight: bold;");
            }
            // A TEMPLATE HAS NO CALLER, and who() would read "anonymous" for one -- which is not a
            // fact about the row but an artefact of the fields it does not carry. It is the plainest
            // kind of wrong this window can be: an identity stated that nobody chose.
            // WHEN FIRST, who second. The list is read down the left edge, and these rows are sorted
            // by time -- so the date is the column the eye is already following, while the caller
            // repeats for runs on end. Bruno asked for the swap, 2026-12-16; it had been who-first
            // since the line existed, which put a varying-width name in front of the one field that
            // lines up.
            who.setText(java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(entry.whenMillis()),
                    java.time.ZoneId.systemDefault()).format(WHEN)
                + " · " + (rows.savable() ? entry.who() : "template")
                + (entry.parameters().isEmpty() ? ""
                   : " · " + entry.parameters().size() + " value"
                     + (entry.parameters().size() == 1 ? "" : "s")));
            who.setStyle("-fx-text-fill: " + Theme.muted() + ";");

            setText(null);
            setGraphic(row);
        }
    }

    private String titleOfPanel(String tool) {
        if (PANEL_SETTINGS.equals(tool))
            return "Settings";
        if (PANEL_PROBES.equals(tool))
            return "Read scope";
        if (PANEL_SWEEP.equals(tool))
            return "Sweep";
        if (PANEL_WRITE_SWEEP.equals(tool))
            return "Write sweep";
        if (PANEL_WRITE.equals(tool))
            return "Write scope";
        if (PANEL_HISTORY.equals(tool))
            return "History";
        if (PANEL_SAVED.equals(tool))
            return "Favourites";
        if (PANEL_ENDPOINTS.equals(tool))
            // BUS endpoints, since 2026-12-14. Plain "Endpoints" was unambiguous while there was one
            // kind; the HTTP routes tool beside it made it a question, and the rail now groups the two
            // together, which asks the question twice. The other one stays "HTTP routes": that is what
            // the catalogue, the CI ratchet, the docs and Vert.x's own router all call them, and a name
            // the window used alone would split the vocabulary.
            return "Bus endpoints";
        if (PANEL_ROUTES.equals(tool))
            return "HTTP routes";
        return domainTitle;
    }

    /**
     * Paints each tool to say whether its view is the one on screen.
     *
     * <p>Reads each button's own {@code isSelected} rather than being told, so it can be called both from
     * {@link #syncTools} -- where the state has just changed -- and from {@link #restyleChrome}, where the
     * theme has, without either needing to know what the other knows.
     */
    private void styleTools() {
        for (ToggleButton tool : new ToggleButton[]{domainTool, historyTool, savedTool, settingsTool,
                                                    endpointsTool, routesTool, sweepTool, probesTool}) {
            String fill = tool.isSelected()
                ? "-fx-background-color: " + Theme.toolSelected() + "; -fx-background-radius: 5;"
                : "-fx-background-color: transparent;";
            // Stating the background removes Modena's focus ring, which is itself a background layer, so
            // focus is drawn here or not at all -- and a tool bar you cannot see your way around with the
            // keyboard is worse than one that looks slightly busier.
            String focus = tool.isFocused()
                ? " -fx-border-color: " + Theme.focusRing() + "; -fx-border-width: 2; -fx-border-radius: 4;"
                : "";
            tool.setStyle(fill + focus);
        }
    }

    /**
     * A hairline across the rail, marking where one group of tools ends and the next begins.
     *
     * <p>Narrower than the 32-pixel buttons on purpose: a rule the full width of the rail reads as the
     * edge of something, while an inset one reads as a gap between neighbours, which is what it is.
     */
    private javafx.scene.layout.Region railDivider() {
        javafx.scene.layout.Region line = new javafx.scene.layout.Region();
        line.setMinSize(20, 1);
        line.setPrefSize(20, 1);
        line.setMaxSize(20, 1);
        railDividers.add(line);
        return line;
    }

    /**
     * The vertical bar: which view the left panel holds.
     *
     * <p>A column of buttons outside the SplitPane, so something stays on screen to bring a closed panel
     * back. A third tool is another button here, another view built in start(), and another branch in
     * {@link #chooseTool} -- the shape does not change again.
     */
    private javafx.scene.Node buildToolBar() {
        // Only what the buttons ARE. Which one is pressed, and what each tooltip offers to do, describe
        // the PANEL's state and belong to syncTools() -- which runs before this method and would otherwise
        // be overwritten here: the tooltip said "Show the Domain panel" at startup while the panel was
        // showing, because a default set afterwards wins however correct the thing it replaced was.
        domainTool.setGraphic(Icons.domain(18));
        probesTool.setGraphic(Icons.probes(18));
        sweepTool.setGraphic(Icons.sweep(18));
        historyTool.setGraphic(Icons.history(18));
        savedTool.setGraphic(Icons.star(18));
        // THE SERVER'S OWN GLYPH, the one the header puts beside the host. It means the same thing in
        // both places -- this is the server, not the model -- and that is the distinction the panel is
        // for: everything else on the rail asks what a STATEMENT may do.
        endpointsTool.setGraphic(Icons.server(18));
        routesTool.setGraphic(Icons.globe(18));
        settingsTool.setGraphic(Icons.settings(18));
        for (ToggleButton tool : new ToggleButton[]{domainTool, historyTool, savedTool, settingsTool,
                                                    endpointsTool, routesTool, sweepTool, probesTool}) {
            tool.setPrefSize(32, 32);
            tool.setMinSize(32, 32);
            tool.setMaxSize(32, 32);
            // Focus is painted by styleTools(), so it has to be told when focus moves.
            tool.focusedProperty().addListener((o, was, focused) -> styleTools());
        }
        // THREE GROUPS, BY HOW OFTEN A TOOL IS WANTED rather than by what it is about. Bruno's
        // arrangement, 2026-12-14, and it replaces an order that ran from what the model holds, through
        // what a statement may do with it, to the calls that are not statements at all.
        //
        // That earlier order was a taxonomy, and it was a good one: Sweep sat under Domain because a
        // sweep is a walk through the domain, Scope followed as the curated cases, Endpoints came after
        // as the calls that are not statements. What it was not was a description of a working day. The
        // first group is now what gets opened constantly -- the model, what was asked before, what was
        // kept, and the preferences. The second is the two surfaces a caller can reach. The third is the
        // security testing, which is deliberate work somebody sits down to do, not a glance.
        //
        // A tool in the wrong group is now worse than it was in the wrong position, because the dividers
        // promise that the grouping means something. A new tool belongs in one of the three or in a
        // fourth, and never silently at the end.
        toolBar = new HBox(new VBox(4, domainTool, historyTool, savedTool, settingsTool,
                                    railDivider(),
                                    endpointsTool, routesTool,
                                    railDivider(),
                                    sweepTool, probesTool));
        ((VBox) toolBar.getChildren().get(0)).setAlignment(Pos.TOP_CENTER);
        toolBar.setPadding(new Insets(6, 4, 6, 4));
        restyleToolBar();
        return toolBar;
    }

    /**
     * Every slot the cache knows, live or remembered, with the chosen one kept if it is still usable.
     *
     * <p><b>A remembered slot is offered but never rested on.</b> It is drawn grey and says "(expired)",
     * and choosing it opens the sign-in dialog rather than becoming the caller — so this method must not
     * leave the picker sitting on one either, which it would do every time a session timed out while the
     * window was idle. The selection then falls to the visitor with no session, and the status line says
     * so: dropping to anonymous in silence is the identity-changing-by-itself failure this window is
     * arranged to prevent, and the fix for it is to say it out loud, not to hide the row.
     */
    private void refreshSlots() {
        List<SessionCache.Slot> found;
        try {
            found = new SessionCache(Path.of("conf")).allSlots(System.currentTimeMillis());
        } catch (Exception e) {
            found = List.of();
        }
        List<Caller> callers = new java.util.ArrayList<>(found.stream()
            .map(slot -> new Caller(slot.name(), slot, slot.current(), Kind.SLOT)).toList());
        // Always offered, even with nothing signed in anywhere: asking what a visitor can read is a
        // question that needs no identity, only a host.
        callers.add(ANONYMOUS);
        callers.add(SIGN_IN);
        // READ THE INTENT FIRST. Replacing the items fires the picker's own action handler, which writes
        // these two fields — so reading them afterwards read what the repopulation had just reset them to,
        // never what the caller of this method wanted. Signing in then left the window on 'anonymous'
        // while the query ran as the person who had just signed in: the heading said one caller and the
        // tool asked as another, which is the one failure this whole window is arranged to prevent.
        String wanted = selectedSlot;
        boolean wantedAnonymous = anonymousCaller;
        slotPicker.getItems().setAll(callers);
        Caller keep = callers.stream()
            .filter(c -> wantedAnonymous ? c.anonymous()
                                         : c.kind() == Kind.SLOT && c.live() && c.name().equals(wanted))
            .findFirst()
            .orElseGet(() -> callers.stream().filter(c -> c.current() && c.live()).findFirst()
                .orElse(ANONYMOUS));
        // Said only when the slot that WAS chosen is the one that ran out, so an ordinary refresh with
        // nothing selected stays quiet.
        if (!wantedAnonymous && wanted != null && keep.anonymous()
            && callers.stream().anyMatch(c -> c.kind() == Kind.SLOT && !c.live() && c.name().equals(wanted)))
            status.setText("'" + wanted + "' expired after " + SessionCache.TTL_MILLIS / 60000
                           + " minutes. This window is a signed-out visitor until you pick it again and"
                           + " sign in.");
        // HERE and not left to the picker's action handler: previousCaller is written before setValue,
        // so the handler never sees a switch. This is the path that restores the last session at
        // startup, and without it "marks for" stayed on the visitor after every restart.
        boolean switched = noteCallerSwitch(previousCaller, keep);
        previousCaller = keep;
        slotPicker.setValue(keep);
        anonymousCaller = keep.anonymous();
        selectedSlot = keep.anonymous() ? null : keep.name();
        pointHeaderAtCaller(switched, keep);
        // THE SAME REBUILD as the picker's own handler, and this is the path that matters most: it is
        // the one that restores the last session at startup, where the list has never been built with a
        // caller in it at all.
        if (switched)
            syncCensusCallers();
        // A slot may have lapsed since the last look, which is what this method exists to notice -- so
        // the tab in front is asked whether it can still repeat itself.
        refreshRerunable();
        // The Settings view counts the same rows this method has just re-read, and it is built once and
        // left open beside the picker -- so without this it would go on claiming a count from whenever it
        // was last looked at.
        showRemembered();
        showCaller();
    }

    /**
     * Run's state from a reason of {@link #showCaller}'s, composed with the session-wide hold.
     *
     * <p>EVERY exit of showCaller goes through this, and that is the whole of it. {@code setBusy(true)}
     * disables Run and then calls showCaller LAST, whose own closing line said
     * {@code run.setDisable(false)} — so a sweep started with Run live, and a statement pressed during
     * one went down the connection the sweep was switching callers on. Both call
     * {@code CallerSession.restore}: a count can be answered as the statement's caller and written into
     * the census as somebody else's, which is a wrong number in an audit file. The run that found this
     * reported "1 step broke in this tool" and left the sweep's result tab showing the statement's
     * description — the visible half of a hazard whose other half is silent.
     *
     * <p>{@link #setRunning} composes the same flag and its comment records the same bug being fixed on
     * that path: "a statement finishing used to re-enable it anyway". This is the path that was missed,
     * and Sign out two lines above composes it correctly, which is how it survived a reading. Composed
     * in ONE place rather than at each of showCaller's six exits, because six is six chances to forget
     * and this is the second time one was forgotten.
     */
    private void offerRun(boolean refuse) {
        run.setDisable(refuse || sessionBusy);
    }

    /**
     * Who the next statement will be asked as — read from the cache the terminal shares, on every refresh.
     *
     * <p>Named here for the same reason the prompt names it: an answer that looks right is indistinguishable
     * from an answer that is right, and the only thing that distinguishes them is who asked. The host is
     * shown beside the slot because this tool reaches production as well as staging, and {@code fo} alone
     * reads identically for both.
     */
    private void showCaller() {
        // Here rather than where a caller is chosen, because two paths choose one — the picker and a
        // refresh — and the probe caught the second forgetting: Sign out stayed enabled on the anonymous
        // caller, where it does nothing. A button that looks live and is not is worse than one that is
        // absent, because the next thing it teaches is that the others may be lying too.
        // THREE reasons, composed. The first is the mutex: a run in flight owns the process's identity,
        // and signing out would end the session it is reading with. The other two are this button's own.
        // FOUR reasons now. The fourth is the transaction's: its writes were confirmed for this
        // caller and are sent as whoever the window names at commit time, so ending that session
        // underneath it would commit them as somebody else -- or as nobody.
        signOut.setDisable(sessionBusy || writeBatch.isOpen() || anonymousCaller
                           || selectedSlot == null);
        styleServerMark();
        try {
            ServerEndpoint named = windowServer();
            // Locked once the bus is up: a process talks to one server, so the control stops offering a
            // choice it could not honour, rather than taking one and refusing later.
            ServerEndpoint pinned = ClientRuntime.pinnedEndpoint();
            // Disabled, but NOT dimmed: JavaFX renders a disabled control at 0.4 opacity, which left the
            // one piece of text saying which server everything is talking to the palest thing on screen.
            // An inline opacity wins over that rule, so it stays as readable as it was and the tooltip
            // says why it can no longer be changed.
            serverBox.setDisable(pinned != null);
            serverBox.setStyle(pinned != null ? "-fx-opacity: 1;" : "");
            serverBox.setTooltip(pinned == null ? null : new Tooltip(
                "Connected to " + pinned.describe() + ". One process talks to one server, so this is"
                + " settled for the life of this window — open another for another server."));
            if (pinned != null && named != null && !pinned.equals(named))
                serverBox.setValue(pinned.describe());
            if (anonymousCaller) {
                callerText.set(named == null
                    ? "anonymous — name a server above and this reads as a signed-out visitor."
                    : "anonymous — a signed-out visitor · " + named.describe());
                offerRun(named == null);
                return;
            }
            SessionCache cache = new SessionCache(Path.of("conf"));
            String slot = selectedSlot;
            SessionCache.Entry entry = slot == null
                ? cache.load(System.currentTimeMillis())
                : cache.load(System.currentTimeMillis(), slot);
            if (entry == null) {
                // Reachable without a refresh: a slot can run out while this window sits on it, and the
                // picker only re-reads as it drops down. So this names the slot and the way back in THIS
                // window -- telling somebody to go to a terminal when the answer is one click away in
                // front of them is the kind of help that reads as a shrug.
                callerText.set(slot == null
                    ? "No session — pick a caller above, or sign in with: scripts/kbs signin"
                    : "'" + slot + "' has no session now — pick it in the picker above to sign back in.");
                offerRun(true);
                return;
            }
            // Refused HERE rather than on the next query. The bus is a process-wide singleton, so once this
            // window has connected it answers for that host whatever a later statement names — and the step
            // that was wrong is the switch, not the statement that followed it.
            ServerEndpoint wanted = ServerEndpoint.parse(entry.server());
            ServerEndpoint held = ClientRuntime.pinnedEndpoint();
            if (held != null && wanted != null && !held.equals(wanted)) {
                callerText.set(entry.username() + " · " + entry.server()
                               + " — this window is connected to " + held.describe()
                               + ". One window, one server: open a second window for the other.");
                offerRun(true);
                return;
            }
            // The slot's session was minted on ITS server and is worthless anywhere else, so a header
            // pointing elsewhere is refused here rather than at the first query — the header is the thing
            // that was changed, and this is the moment to say so.
            ServerEndpoint slotServer = ServerEndpoint.parse(entry.server());
            if (named != null && slotServer != null && !named.equals(slotServer)) {
                callerText.set(entry.username() + " · " + entry.server()
                               + " — that session belongs to this server, not the one named above.");
                offerRun(true);
                return;
            }
            callerText.set(entry.username() + " · "
                           + (entry.audience() == null ? "unknown arm" : entry.audience().optionValue())
                           + " · " + entry.server());
            offerRun(false);
        } catch (Exception e) {
            callerText.set("The session cache could not be read: " + e.getMessage());
            offerRun(true);
        }
    }

    /**
     * The same statement asked by NOBODY — what a signed-out visitor may read.
     *
     * <h3>Forgetting is the whole thing, and it is not optional</h3>
     *
     * <p>A window that has already run as somebody holds that session in this process's client state, and
     * a read issued without clearing it is answered AS THAT PERSON while the screen says "anonymous". That
     * is not hypothetical: it is the leak found on 2026-11-28, where an anonymous probe answered as
     * whoever had last signed in, and it went unnoticed because a plausible number from the wrong caller
     * looks exactly like a plausible number from the right one. {@code forgetInheritedSession} is called
     * on every anonymous run, after connecting and before asking, for that reason alone.
     *
     * <p>The host comes from the last caller that had one, because a visitor names no server of their own.
     */
    private Result executeAnonymously(String statement, Object[] parameters, String[] names) throws Exception {
        ServerEndpoint endpoint = windowServer();
        if (endpoint == null)
            throw new IllegalStateException("An anonymous read still needs a server to ask. Name one in the"
                + " header: a signed-out visitor carries no session, so there is nothing else to read it"
                + " from.");
        try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(endpoint, timeoutMillis)) {
            CallerSession.forgetInheritedSession();
            // One read, both told -- the agreement execute() explains, on the path that has no session.
            boolean claimsRuntime = useDqlRuntime;
            DqlResult result = new DqlRunner(KbsDataSource.ID, timeoutMillis, claimsRuntime)
                .run(statement, parameters, names);
            DqlEntityTable.Table entities = DqlEntityTable.from(KbsDataSource.ID, statement, result,
                                                                claimsRuntime);
            // THE SAME TWO READINGS the signed-in path builds. This path built ONE and the Raw toggle
            // was dead for every anonymous run -- on the tier this window exists to probe, and the one
            // where what the server actually sent is most worth seeing. It was not a decision: the
            // pair was added to execute() and this method was left as it was.
            return bothReadings(result, statement, entities, claimsRuntime, ", read with NO session");
        }
    }

    /**
     * Whether rows from an anonymous read may be shown — asked once, then remembered for this window.
     *
     * <h3>The count is usually the whole finding</h3>
     *
     * <p>The terminal makes this {@code --confirm-personal-data} and calls it a speed bump rather than a
     * prohibition, and the reasoning carries over exactly. With no session there is no caller to attribute
     * the read to, and what a signed-out caller can reach is BY DEFINITION exposed — so these rows are the
     * likeliest in this tool to hold somebody's details. Knowing that forty rows came back answers the
     * security question; putting forty names on a screen does not answer it any better.
     *
     * <p>Remembered for the window rather than asked each time, as the REPL's flag is remembered for the
     * session: somebody deliberately checking what a visitor can read will run twenty statements, and a
     * dialog on each would be answered without being read by the third.
     */
    private boolean allowAnonymousRows(int rowCount, RowsConsent consent) {
        if (anonymousRowsAllowed.get())
            return true;
        // ONE ANSWER PER RUN, whichever way it goes. The window-wide flag below only remembers a YES --
        // a NO means "not these rows", not "never again" -- so without this a batch of nine asked nine
        // times for a decision the operator plainly made once. Scoped to the run rather than kept,
        // because the next run is a new question with a new count in it, and the count is the finding.
        if (consent.answer != null)
            return consent.answer;
        Alert alert = themedAlert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Rows readable with no session");
        alert.setHeaderText(rowCount + " row" + (rowCount == 1 ? "" : "s") + " came back to a caller with"
                            + " NO session. Show them?");
        alert.setContentText("That count is the finding. These are the likeliest rows in this tool to hold"
            + " somebody's details, because what a signed-out caller can reach is by definition exposed."
            + " Showing them is not refused — but the count already answers the question. This choice is"
            + " remembered until the window is closed.");
        boolean yes = alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
        consent.answer = yes;
        anonymousRowsAllowed.set(yes);
        return yes;
    }

    /**
     * One answer to the anonymous-rows question for a whole run.
     *
     * <p>A holder rather than a field, so it dies with the run that created it. The window-wide property
     * beside it is a different promise — it remembers a YES until the window closes — and conflating the
     * two would turn "do not show me these nine" into "do not show me anything, ever", which is a
     * decision nobody made.
     */
    private static final class RowsConsent {
        Boolean answer;
    }

    /**
     * Points the header at a caller's own server -- but only when the caller actually CHANGED.
     *
     * <p>ONLY ON A SWITCH, because {@link #refreshSlots} runs every time the picker DROPS DOWN, not
     * only when a session is restored. Unconditionally, it meant that opening the caller list put the
     * header back to the selected slot's server -- so an operator who pointed the header at
     * production and then opened the picker to choose "Sign in..." had that choice undone before
     * they could make it, and the sign-in dialog that followed named staging. Which is the dangerous
     * direction: a production password typed into a dialog that says staging is a production
     * password sent to the staging server. Reported by Bruno, 2026-12-16, with the header visibly on
     * production one screenshot before the dialog said staging.
     *
     * <p>THE CENSUS SELECTOR ALREADY HAD THIS FAULT AND THIS FIX -- see "Re-listing the same session
     * is not a switch" in CensusFollowsSessionCheck. The header is the same shape of state reacting
     * to the same re-listing, and was the one place still doing it unconditionally.
     *
     * <p>A startup restore is a switch ({@code from == null}), so the header still follows the
     * session that is put back when the window opens.
     */
    private void pointHeaderAtCaller(boolean switched, Caller keep) {
        if (switched && !keep.anonymous())
            serverBox.setValue(keep.identity().server());
    }

    /** What the header names, or null when it names nothing this tool can parse. */
    private ServerEndpoint windowServer() {
        String typed = serverBox.getEditor().getText();
        if (typed == null || typed.isBlank())
            typed = serverBox.getValue();
        // A bare "staging.kadampabookings.org" is what somebody types; assumeScheme makes it wss:// — and
        // ws:// only for a visibly local host, never for a remote one. See it for why parse() itself
        // still refuses to guess.
        return ServerEndpoint.parse(ServerEndpoint.assumeScheme(typed));
    }

    /** What has answered before, plus whatever the cached slots were minted on. */
    private List<String> knownServers() {
        java.util.LinkedHashSet<String> servers =
            new java.util.LinkedHashSet<>(new ServerHistory(Path.of("conf")).load());
        try {
            // allSlots, not slots: the host a remembered identity was minted on is exactly the host the
            // operator is about to sign back in to, and dropping it when the token expired meant typing
            // it again.
            for (SessionCache.Slot slot : new SessionCache(Path.of("conf")).allSlots(System.currentTimeMillis()))
                if (slot.identity().server() != null)
                    servers.add(slot.identity().server());
        } catch (Exception e) {
            // The history alone is enough to offer; an unreadable cache is the caller picker's problem.
        }
        return List.copyOf(servers);
    }

    /**
     * Opens the sign-in dialog, fixed to this window's server once it has one.
     *
     * <p>Fixed rather than refused afterwards: the bus is one per process, so a sign-in to another host
     * cannot work, and finding that out after typing a password is the wrong moment to learn it.
     *
     * <p>{@code remembered} is the expired slot being signed into again, or null for a sign-in that
     * starts from nothing. It fills the dialog in: the arm, the slot name and the username are all things
     * the cache already knows, and re-typing them was the whole friction that kept the operator signed in
     * as one identity rather than comparing two. <b>Nothing secret is prefilled</b> — the password or the
     * browser approval is still the step that has to happen, which is the point: this saves typing, not
     * authentication.
     */
    /**
     * Which host a sign-in should go to, decided from facts rather than from a control.
     *
     * <p>The pinned endpoint first, because the bus is one per process and a sign-in anywhere else cannot
     * work. Then a resumed slot's OWN server, because that is the host the identity belongs to and the
     * one the operator means by clicking its row. The header last, for a sign-in that starts from
     * nothing.
     *
     * <p>Read BEFORE the picker is restored. See the handler: restoring it re-enters the handler and
     * rewrites the header, so a host read afterwards is the previous caller's, not this one's.
     */
    private ServerEndpoint signInEndpoint(Caller resuming) {
        ServerEndpoint pinned = ClientRuntime.pinnedEndpoint();
        if (pinned != null)
            return pinned;
        if (resuming != null && resuming.identity() != null && resuming.identity().server() != null) {
            ServerEndpoint slotServer = ServerEndpoint.parse(resuming.identity().server());
            if (slotServer != null)
                return slotServer;
        }
        return windowServer();
    }

    private void openSignIn(Stage owner, Caller remembered, ServerEndpoint endpoint) {
        if (endpoint == null) {
            status.setText("✖ Name a server in the header first — a sign-in has to happen somewhere.");
            return;
        }
        SignInDialog dialog = new SignInDialog(owner, endpoint, slotName -> {
            selectedSlot = slotName;
            anonymousCaller = false;
            refreshSlots();
            status.setText("Signed in; '" + slotName + "' is now this window's caller.");
            // The write panel's callers are the slots holding a session, and one has just
            // appeared. Built once at startup it would stay empty for the whole run -- which
            // is what the sweep panel's own listeners were added to stop, and what this
            // panel did on its first outing: signed in as 'fo', offered nothing.
            // AND IT BECOMES THE CALLER, because the line above has just said it is. A picker left
            // on the previous slot would contradict the status bar about who a run writes as.
            refreshWriteCallers(slotName);
        }, this::openInBrowser);
        if (remembered != null)
            dialog.resume(remembered.name(), remembered.identity());
        dialog.show();
    }

    /**
     * Hands a URL to the desktop's own browser.
     *
     * <p>{@code HostServices.showDocument} is the only way out of a JavaFX process to a browser, and it
     * answers nothing at all — no result, no exception on a desktop that ignores it. So the failure that
     * can be seen is reported here and the rest is covered by the dialog saying what to do if no window
     * appears.
     */
    private void openInBrowser(String url) {
        try {
            getHostServices().showDocument(url);
        } catch (RuntimeException e) {
            status.setText("✖ This desktop would not open " + url + " — copy the link instead.");
        }
    }

    /**
     * Ends the selected slot's session and forgets its token.
     *
     * <p>One slot, never all of them: the terminal's {@code signout} takes every session by default
     * because a token on a disk is the risk it is about, but a button beside a picker means the identity
     * the picker is naming. Taking three others with it would be a surprise, and a surprising destructive
     * default is how somebody ends a colleague's session.
     */
    private void signOutSelected() {
        String slot = selectedSlot;
        if (slot == null || anonymousCaller)
            return;
        signOut.setDisable(true);
        windowOperationRunning = true;
        status.setText("Signing out…");
        syncStatusSpinner();
        new Thread(() -> {
            try {
                SessionCache cache = new SessionCache(Path.of("conf"));
                SessionCache.Entry entry = cache.load(System.currentTimeMillis(), slot);
                if (entry != null) {
                    ServerEndpoint endpoint = ServerEndpoint.parse(entry.server());
                                try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(endpoint, timeoutMillis)) {
                        CallerSession.restore(entry, timeoutMillis).signOut(timeoutMillis);
                    }
                }
                cache.clear(slot);
                Platform.runLater(() -> {
                    windowOperationRunning = false;
                    status.setText("Signed out of '" + slot + "'; its token is gone from the cache.");
                    // The other half of the sign-in refresh: a slot that has just signed out must stop
                    // being offered as something to write as. Pressing Run would refuse it anyway --
                    // the gate re-reads the cache -- but a caller in the list that cannot be run as
                    // reads as a broken panel rather than a signed-out slot.
                    refreshWriteCallers();
                    syncStatusSpinner();
                    refreshSlots();
                });
            } catch (Exception e) {
                // The cache entry is cleared even when the server could not be told: a token this window
                // can no longer present is the safer half of the job, and leaving it cached because the
                // network failed would be the wrong way round.
                try {
                    new SessionCache(Path.of("conf")).clear(slot);
                } catch (Exception ignored) {
                    // Nothing further to try; the message below says what happened.
                }
                Platform.runLater(() -> {
                    windowOperationRunning = false;
                    status.setText("✖ " + e.getMessage() + " — the cached token was removed anyway.");
                    syncStatusSpinner();
                    refreshSlots();
                });
            }
        }, "kbs-ui-signout").start();
    }

    /**
     * What was typed for a statement's parameters last time, for as long as this window is open.
     *
     * <p>IN MEMORY, NEVER ON DISK — the statement pad is saved to {@code conf/} and this is deliberately
     * not part of it. The repl states the same rule for itself: a cart uuid or a query parameter is
     * recallable while it is open and is never written down. A parameter is whatever the operator pasted,
     * and this tool asks about real people.
     *
     * <p>Keyed by the statement, so editing one starts its values afresh rather than carrying a number
     * from the query it used to be.
     */
    private final java.util.Map<String, String[]> lastParameters = new java.util.HashMap<>();


    /**
     * The tab a run should land in: the one in front, unless it has been kept.
     *
     * <p>Called on the FX thread BEFORE the query starts, never when it comes back. A run that chose its
     * tab on arrival would be choosing after the operator had had time to switch tabs, pin one, or start
     * another run — and would then write an answer into whatever happened to be in front. Choosing first
     * also means "Running…" appears on the tab that will hold the answer.
     */
    private ResultView targetView(boolean settingAsksNew) {
        ResultView current = currentView();
        return ResultRules.opensNewTab(current != null, current != null && current.pinned,
                                       settingAsksNew)
            ? addView() : current;
    }

    /** The tab in front, or null before the first one exists. */
    private ResultView currentView() {
        javafx.scene.control.Tab tab = results.getSelectionModel().getSelectedItem();
        return tab == null ? null : (ResultView) tab.getUserData();
    }

    /**
     * Opens a tab and puts it in front.
     *
     * <p>Closing is allowed on every tab, including the last — and closing the last opens a fresh one, so
     * the window always has somewhere to put the next answer. A policy that protected the last tab would
     * be a rule to explain; an empty tab explains itself.
     */
    private ResultView addView() {
        ResultView view = new ResultView();
        // AT BIRTH, not only when the spinner next moves. A tab opened after the size was changed
        // would otherwise show its statement at the default while the pad above it is at 17 -- and
        // the setting is remembered, so it would be wrong from the first tab of every session.
        view.setStatementFontSize(layout.editorFontSize());
        // AT BIRTH, like the font size above and for the same reason: a tab built later would
        // otherwise have no way to reach the raw reading at all, and the lack would be invisible
        // until somebody right-clicked and nothing happened.
        view.table.setContextMenu(tableMenu);
        view.saveEdits.setOnAction(pressed -> saveEdits(view));
        view.cancelEdits.setOnAction(pressed -> cancelEdits(view));
        view.showStatement(showStatement.isSelected());
        retitle(view);
        // Dark until something lands, as Copy is. Set here as well as in showCurrentView, because the
        // select() below fires that listener before this method returns and a later caller could
        // reasonably expect the tab to be fully dressed on the way out.
        pin.setDisable(true);
        view.tab.setOnClosed(e -> {
            if (results.getTabs().isEmpty())
                addView();
        });
        results.getTabs().add(view.tab);
        results.getSelectionModel().select(view.tab);
        return view;
    }

    /**
     * Points Copy, the status line and the pin at whichever tab is now in front.
     *
     * <p>The status bar is the part that matters. It says things like "20 rows · as super", and leaving
     * that under a grid fetched as somebody else is the plausible-number-from-the-wrong-caller failure
     * this whole window is arranged against — so the bar follows the tab rather than the clock.
     */
    private void showCurrentView() {
        ResultView view = currentView();
        if (view == null)
            return;
        syncPin(view);   // which disables it too, so there is one place that decides that
        // SHAPES TOO, which this used to leave alone: it synced Raw and not Tree, so stepping from a
        // tab showing a tree to one showing a grid left Tree lit over a table.
        syncShapes(view);
        copy.setDisable(!view.hasSomethingToCopy());
        refreshRerunable();
        status.setText(view.message);
        // The bar follows the tab, so the spinner has to as well: clicking from the statement being run
        // to the one that already answered must stop it, and clicking back must start it again.
        syncStatusSpinner();
    }

    /**
     * Shows or hides the statement on EVERY tab, which is what the one toggle promises.
     *
     * <p>All of them and not just the one in front: the toggle is window-wide, and a flip that left the
     * other tabs as they were would make the control mean "this tab, for now", which is not what it
     * says and not what comparing two callers wants.
     */
    private void applyShowStatement() {
        boolean showing = showStatement.isSelected();
        for (javafx.scene.control.Tab tab : results.getTabs()) {
            ResultView view = (ResultView) tab.getUserData();
            if (view != null)
                view.showStatement(showing);
        }
    }

    /** Keeps or releases the tab in front, and says so on the tab itself. */
    private void pinCurrent(boolean pinned) {
        ResultView view = currentView();
        if (view == null)
            return;
        view.pinned = pinned;
        pin.setText(pinned ? "Pinned" : "Pin");
        retitle(view);
    }

    /**
     * Why the toggle changes its WORD rather than only its shade.
     *
     * <p>Modena derives a pressed ToggleButton from {@code -fx-base}, which in the dark theme lands
     * within a few percent of the bar behind it — this window has already been caught by that once, on
     * the tool bar, where a chosen tool looked exactly like an unchosen one. Overriding the background
     * here would work and would cost the focus ring, which is the trade that had to be unpicked there.
     * A word costs nothing and cannot be themed away.
     */
    private void syncPin(ResultView view) {
        pin.setSelected(view.pinned);
        pin.setText(view.pinned ? "Pinned" : "Pin");
        pin.setDisable(!view.answered);
    }

    /**
     * Names a tab after what is in it: who asked, and what came back.
     *
     * <p>The caller is not decoration. Two grids side by side with nothing to tell them apart is worse
     * than one grid, because the comparison this feature exists for is between CALLERS — and a tab
     * reading "Result 2" invites exactly the reading error the tool is built to prevent.
     */
    private void retitle(ResultView view, String caller, String what) {
        view.caller = caller;
        view.outcome = what;
        retitle(view);
    }

    /**
     * Names a tab that has finished, and lets it be pinned.
     *
     * <p>Every ending comes through here — rows, no rows, a refusal, a plan, a capture that never
     * arrived, rows withheld from an anonymous read — so none of them can leave Pin disabled over an
     * answer. The two IN-PROGRESS titles ("running…", "analyzing…") deliberately do not: there is
     * nothing to keep yet.
     */
    private void settled(ResultView view, String caller, String what) {
        view.answered = true;
        // Here and not in each of the eleven endings, for the reason the javadoc above gives: this is
        // the funnel every one of them already passes through, so there is no ending that can forget it
        // and leave a tab spinning over an answer that arrived.
        view.showRunning(false);
        // The session that just answered is live by definition; asking the cache again here would only
        // be a chance to disagree with what the run itself proved.
        view.originLive = true;
        retitle(view, caller, what);
        if (view == currentView()) {
            pin.setDisable(false);
            syncRerun();
            // Every ending writes its own description a moment after this and would sync there too. It
            // is here as well because that is a convention rather than a rule, and the failure if one
            // ending ever skips it is an arc turning forever over a finished result.
            syncStatusSpinner();
        }
    }

    /**
     * Draws the tab: its name, the pin when it is kept, and a tooltip carrying what a title has no room
     * for.
     *
     * <p>A PIN rather than the word it replaced. The stakes here are small — a pinned tab only
     * means the next Run opens beside it — so the compact, conventional signal wins, which is the
     * opposite call from the expired-caller row, where the difference decides whether clicking answers a
     * query or asks for a password. The word has not gone: the toggle below still reads "Pinned", and
     * so does the tooltip, so nothing rests on seeing a twelve-pixel picture.
     *
     * <p>A NEW icon node each time, never one kept and re-used. A JavaFX node has a single parent, so
     * handing the same graphic to two tabs silently moves it from the first to the second.
     */
    private void retitle(ResultView view) {
        view.tab.setText(view.caller.isBlank() ? view.outcome : view.caller + " · " + view.outcome);
        view.tab.setGraphic(view.pinned ? Icons.pin(12) : null);
        // The identity is in here as well as on the strip, because the strip can be switched off and
        // this cannot: a tab must always be able to say whose answer it is holding.
        Tooltip full = new Tooltip(view.tab.getText() + (view.pinned ? "  (pinned)" : "")
                                   + (view.origin.describe().isEmpty()
                                      ? "" : "\n" + view.origin.describe())
                                   + (view.statement.isBlank() ? "" : "\n\n" + view.statement));
        full.setWrapText(true);
        full.setMaxWidth(520);
        view.tab.setTooltip(full);
    }

    /** What a tab calls the caller it ran as. */
    private String callerLabel() {
        return anonymousCaller ? "anonymous" : selectedSlot == null ? "?" : selectedSlot;
    }

    /** How long to wait for a capture after the caller under test has run. */
    private static final long ANALYZE_WAIT_MILLIS = 25_000;

    /**
     * Shows the plan of the SQL this statement becomes <b>for the selected caller</b>, scope included.
     *
     * <h3>Three steps, two identities, one connection</h3>
     *
     * <p>Arm as the administrator, run as the caller under test, collect as the administrator. The plan of
     * a scoped read IS the scope predicate, and the callers whose plans are worth seeing — a guest, a
     * member, a signed-out visitor — are exactly the ones who must not be shown it. So the measurement is
     * taken under their scope and the answer is delivered to somebody entitled to read it; the caller under
     * test runs an ordinary read it was already allowed to run, and needs no new permission at all.
     *
     * <p>It works because all three steps happen on ONE connection from ONE process, so the server sees one
     * run id throughout — which is what the capture is keyed on, and what stops a stranger running the same
     * statement from being captured instead.
     */
    private void analyzeStatement() {
        List<Chosen> selection = chooseStatements();
        if (selection.isEmpty())
            return;
        // ONE statement, even when several are selected. An analysis is three steps on one connection
        // with an arm that expires in a minute; doing that nine times over would be nine arms, nine
        // waits and a window busy for a long time on something nobody asked for in those words. The
        // first is taken and the status says so, rather than refusing a selection that Run accepts.
        Chosen chosen = selection.get(0);
        if (selection.size() > 1)
            status.setText("Analyzing the first of " + selection.size() + " selected statements.");
        String statement = chosen.statement();
        // ONE blanked copy, used for the arm, the read and the capture key alike. The capture is matched
        // on the statement text, so arming with one spelling and running with another would collect
        // nothing and report it as a plan that never arrived.
        String sent = DqlComments.blank(statement);
        // THE SAME QUESTION RUN ASKS. An analysis is not a dry run: DqlAnalyze arms the server over the
        // bus with this very statement, so a statement that cannot be parsed is logged as a refusal
        // there exactly as a Run of it would be. Half a gate is no gate.
        if (!mayGoUnparsed(sent, chosen.which()))
            return;
        QueryParameters.Found found = QueryParameters.of(KbsDataSource.ID, sent);
        if (found.problem() != null) {
            status.setText("✖ " + found.problem());
            return;
        }
        int needed = found.count();
        Object[] parameters = new Object[needed];
        String[] names = found.isNamed() ? found.names().toArray(new String[0]) : null;
        if (needed > 0) {
            String[] typed = ParameterDialog.ask(stage, statement, found, lastParameters.get(statement));
            if (typed == null)
                return;
            lastParameters.put(statement, typed);
            for (int i = 0; i < needed; i++)
                parameters[i] = QueryParameters.asValue(typed[i]);
        }

        SessionCache.Entry admin, under;
        ServerEndpoint endpoint;
        boolean anonymous = anonymousCaller;
        try {
            SessionCache cache = new SessionCache(Path.of("conf"));
            long now = System.currentTimeMillis();
            admin = cache.load(now, SlotNames.SUPER);
            if (admin == null) {
                // REFUSED, never analysed as the caller instead — that is the one thing this must not do.
                status.setText("✖ Analyze needs a super-administrator session. Sign in to the '"
                    + SlotNames.SUPER + "' slot: a plan of a scoped read contains the scope itself, so it is"
                    + " only ever handed to somebody entitled to read it.");
                return;
            }
            under = anonymous ? null
                : selectedSlot == null ? cache.load(now) : cache.load(now, selectedSlot);
            if (!anonymous && under == null) {
                status.setText("✖ The caller to analyse has no live session any more — pick another.");
                return;
            }
            endpoint = ServerEndpoint.parse(admin.server());
            if (endpoint == null) {
                status.setText("✖ The '" + SlotNames.SUPER + "' session records no usable server.");
                return;
            }
            // Both identities must be on the SAME server, or the arm and the run would not meet: an
            // analysis is three steps on one connection.
            ServerEndpoint otherEnd = anonymous ? windowServer() : ServerEndpoint.parse(under.server());
            if (otherEnd == null || !endpoint.describe().equals(otherEnd.describe())) {
                status.setText("✖ The '" + SlotNames.SUPER + "' session is on "
                    + ServerEndpoint.hostLabel(admin.server()) + " and the caller to analyse is on "
                    + (otherEnd == null ? "no server this window knows" : ServerEndpoint.hostLabel(otherEnd.describe()))
                    + ". An analysis arms and runs on one connection, so both must be on one server.");
                return;
            }
        } catch (Exception e) {
            status.setText("✖ " + e.getMessage());
            return;
        }

        String callerName = anonymous ? "anonymous" : under.username();
        setBusy(true);
        // THE TAB IS CHOSEN BEFORE ANYTHING IS WRITTEN, so "Analyzing as…" and the plan that replaces it
        // land in the same place, and a kept tab is not quietly overwritten by an analysis -- Analyze
        // obeys the pin exactly as Run does, or keeping a comparison would last only until you asked
        // what one half of it costs.
        ResultView view = targetView(false);
        view.statement = statement;
        view.statementIsExecutable = true;   // this tab may last have held a scenario
        // Analyze never installed refusal predicates, so without this it SHOWED the previous refusal's
        // red over a captured plan, permanently -- nothing on this path would ever clear it.
        view.markRefusals(name -> false, (owner, field) -> false);
        // The check above has already refused the case where the two identities are on different
        // servers, so the administrator's endpoint IS the host the plan was taken from. The identity
        // recorded is the caller UNDER TEST, whose plan this is, not the administrator who collected it.
        view.origin = anonymous ? ResultOrigin.visitor(endpoint.describe())
                                : ResultOrigin.of(selectedSlot, under);
        view.showStatement(showStatement.isSelected());
        running(view, callerLabel(), "analyzing…", "Analyzing as " + callerName + "…");
        // CLEAR THE PREVIOUS ANSWER FIRST. An analysis takes seconds, and for those seconds the pane would
        // otherwise show the plan of whoever was analysed last — under a status line naming somebody else.
        showInPlanPane(view, "Analyzing as " + callerName + "…",
                       "Arming as '" + SlotNames.SUPER + "', running as " + callerName
                       + ", then collecting the plan.", null);
        copy.setDisable(true);
        SessionCache.Entry adminEntry = admin, underEntry = under;
        ServerEndpoint server = endpoint;
        new Thread(() -> {
            try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(server, timeoutMillis)) {
                // 1 — as the administrator
                CallerSession.restore(adminEntry, timeoutMillis);
                DqlAnalyze.arm(sent, timeoutMillis);
                // 2 — as the caller under test: an ordinary read, refusals included
                String ran = null;
                boolean refused = false;
                if (anonymous)
                    CallerSession.forgetInheritedSession();
                else
                    CallerSession.restore(underEntry, timeoutMillis);
                DqlResult read = null;
                // Only the CALL is guarded: a failure reading the result afterwards is this window's bug,
                // not the server turning the caller away, and reporting it as a refusal would say so.
                try {
                    // The chosen mode, because it decides what SQL the server compiles -- and a plan
                    // captured in the other mode would be a plan of a statement that was not run.
                    read = new DqlRunner(KbsDataSource.ID, timeoutMillis, useDqlRuntime)
                        .run(sent, parameters, names);
                } catch (Exception refusal) {
                    // A refusal is an answer, and a useful one: the statement never became SQL, so there
                    // is no plan and never will be. Waiting for one would be waiting for the arm to expire.
                    refused = true;
                    ran = refusal.getMessage();
                }
                if (!refused)
                    ran = read.rowCount() + " rows read as " + callerName;
                // 3 — as the administrator again
                CallerSession.restore(adminEntry, timeoutMillis);
                DqlAnalyze.Capture captured = refused ? null : awaitCapture(sent);
                String note = ran;
                boolean wasRefused = refused;
                Platform.runLater(() -> {
                    showCapture(view, captured, note, callerName, wasRefused);
                    setBusy(false);
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    status.setText("✖ " + e.getMessage());
                    setBusy(false);
                });
            }
        }, "kbs-ui-analyze").start();
    }

    /** Collects the capture, giving the EXPLAIN time to finish — it is fired off, not awaited, server-side. */
    private DqlAnalyze.Capture awaitCapture(String statement) {
        long giveUpAt = System.currentTimeMillis() + ANALYZE_WAIT_MILLIS;
        DqlAnalyze.Capture result = DqlAnalyze.read(statement, timeoutMillis);
        while (DqlAnalyze.stillComing(result) && System.currentTimeMillis() < giveUpAt) {
            try {
                Thread.sleep(400);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
            result = DqlAnalyze.read(statement, timeoutMillis);
        }
        return result;
    }

    /**
     * Puts the outcome on screen, in place of the rows, with the identity it belongs to.
     *
     * <h3>The pane is ALWAYS replaced, even when there is no plan</h3>
     *
     * <p>It used to leave the previous plan showing and put the bad news in the status line. Analysing as a
     * super administrator and then as a signed-out visitor therefore ended with "refused as anonymous" over
     * a plan headed "Captured for: ModalityUserPrincipal (back-office)" — the earlier caller's answer, one
     * line below a message about a different one. That is the exact confusion this whole design exists to
     * prevent, arriving through the window rather than through the arm.
     */
    private void showCapture(ResultView view, DqlAnalyze.Capture captured, String ran, String callerName,
                             boolean refused) {
        // The answer is brought to the front before anything is said about it. The operator may have
        // switched tabs while the analysis ran, and writing the plan into one tab while the status line
        // describes another is the same mismatch in miniature.
        results.getSelectionModel().select(view.tab);
        if (refused) {
            showInPlanPane(view, "Refused as " + callerName, ran,
                "The statement never became SQL, so there is no plan to show. For a scoped read that is an"
                + " answer in itself: this caller is turned away before the question reaches the database.");
            copy.setDisable(false);
            settled(view, callerLabel(), "refused");
            describe(view, "✖ refused as " + callerName);
            return;
        }
        if (captured == null || !captured.ready()) {
            String why = captured == null ? "nothing came back" : captured.status();
            showInPlanPane(view, "No plan was captured for " + callerName + " (" + why + ")", ran,
                "The read happened, so the server produced SQL for it — but the capture did not arrive. An"
                + " arm is claimed by one occurrence on this connection and expires after a minute; running"
                + " the statement again is the way to ask for another.");
            copy.setDisable(false);
            settled(view, callerLabel(), "no plan");
            describe(view, "✖ " + ran + " — no plan captured (" + why + ")");
            return;
        }
        // The identity FIRST, and never scrolled away, because a plan read as somebody else's is the
        // failure this design exists to prevent — and the server's own answer is more trustworthy here
        // than the picker, which is why getCaller() wins when it has one.
        String header = "Captured for: "
            + (captured.caller() == null ? callerName : captured.caller())
            + (captured.parameters() == null ? "" : "   ·   Parameters: " + captured.parameters());
        showInPlanPane(view, header,
            "-- SQL the server produced, read scope included\n" + captured.sql(),
            "-- EXPLAIN (ANALYZE, BUFFERS)\n" + captured.plan());
        copy.setDisable(false);
        settled(view, callerLabel(), "plan");
        describe(view, ran + " · plan captured");
    }

    /**
     * Fills the three parts of the capture pane, and keeps the whole thing as one block for Copy.
     *
     * <p>Every path through an analysis comes here — a plan, a refusal, a capture that never arrived — so
     * none of them can leave the previous caller's answer behind.
     */
    private void showInPlanPane(ResultView view, String header, String sql, String plan) {
        view.captureHeader.setText(header);
        view.sqlView.setText(sql == null ? "" : sql);
        view.planView.setText(plan == null ? "" : plan);
        view.capturedText =
            header + (sql == null ? "" : "\n\n" + sql) + (plan == null ? "" : "\n\n" + plan);
        view.showPlan();
    }

    /** A run is in flight, or is not. Rerun follows through {@link #syncRerun}. */
    private void setRunning(boolean running) {
        // COMPOSED with the session-wide hold rather than overwriting it. setBusy(true) disables Run
        // for the length of a scenario or a sweep; a statement finishing used to re-enable it anyway,
        // so one statement started during a long run left Run live for the rest of it.
        run.setDisable(running || sessionBusy);
    }

    /**
     * Rerun is offered when Run is AND the tab in front has a statement to re-ask.
     *
     * <p>Derived from Run's own state rather than re-decided here, and that is deliberate: Run is
     * disabled from six places — no server, no session, a session on the wrong host, a run in flight,
     * an analysis in flight — and every one of those is a reason Rerun cannot work either. Spelling the
     * conditions out a second time would mean six chances to forget one, and the symptom would be a
     * live-looking button that fails when pressed.
     */
    private void syncRerun() {
        ResultView view = currentView();
        rerun.setDisable(!ResultRules.offersRerun(!run.isDisabled(),
                                                  view != null && !view.statement.isBlank(),
                                                  view != null && view.statementIsExecutable,
                                                  rerunUsesCurrentSession,
                                                  view != null && view.originLive));
    }

    /** Asks the cache whether the tab in front can still be repeated, then redraws the button. */
    private void refreshRerunable() {
        ResultView view = currentView();
        if (view != null)
            view.originLive = originStillLive(view);
        syncRerun();
    }

    /**
     * Every path that would move the process's identity, for as long as one is using it.
     *
     * <p>Not just the two buttons. {@code ClientSideStateSession} is per process, and a scenario holds it
     * for minutes while switching caller per step — so Sign out (which restores a slot, then ends that
     * session on the server) and the picker (which can open a sign-in that mints a new token) would both
     * mutate it underneath a run in flight. Landing between {@code becomeCaller} and the read, that gives
     * a count answered as one caller and reported under another's name, which is the single failure this
     * window is arranged to prevent: a plausible number from the wrong caller looks exactly like a
     * plausible number from the right one.
     *
     * <p>Sign out's own rule is composed rather than overwritten — see {@link #showCaller} — so releasing
     * the mutex does not re-enable it on the anonymous caller.
     */
    private void setBusy(boolean busy) {
        sessionBusy = busy;
        run.setDisable(busy);
        analyze.setDisable(busy);
        // COMPOSED with the transaction's hold, for the reason setRunning composes with this one: a
        // scenario that ends while a transaction is open must not hand the picker back. A buffered
        // write is sent as whoever the picker names at commit time, so the picker is the transaction's
        // for as long as it has one.
        slotPicker.setDisable(busy || writeBatch.isOpen());
        showCaller();
    }

    /** Whether something is holding the process-wide session. Read by {@link #showCaller}. */
    private boolean sessionBusy;

    /** Runs off the UI thread, because a bus call blocks and a frozen window tells the operator nothing. */
    private void runStatement() {
        List<Chosen> chosen = chooseStatements();
        if (chosen.isEmpty())
            return;
        runAll(chosen, null, false);
    }

    /**
     * Asks again exactly what THIS TAB asked: the same statement, the same values, the same session.
     *
     * <p>The editor is a scratchpad and is expected to move on, so without this, re-asking a pinned
     * result's question means finding it again by hand in a box that no longer holds it. Repeating it
     * with today's values or today's caller would not be a repeat — it would be a new question wearing
     * the old one's label, which is the one thing a comparison tool must not produce.
     *
     * <p><b>It moves the picker to the tab's own caller before it runs</b>, rather than running behind
     * it. This window's load-bearing invariant is that the picker says who is asking; a button that
     * asked as somebody the picker was not showing would be the precise failure the whole design is
     * arranged against, even while doing exactly what its label promises. Moving the picker keeps both
     * true at once — and it is also why {@link #syncRerun} refuses when that caller is no longer
     * available, since the alternative would be to ask as whoever happens to be selected and call it a
     * repeat.
     */
    private void rerunStatement() {
        ResultView view = currentView();
        if (view == null || view.statement.isBlank())
            return;
        if (!rerunUsesCurrentSession) {
            // Checked AGAIN here, not merely when the button was last drawn. A session can lapse
            // between the two, and the window re-reads the cache on focus rather than on a timer, so
            // the button may be a few seconds out of date at the moment it is pressed.
            if (!originStillLive(view)) {
                status.setText("✖ " + view.origin.describe() + " is not available any more, so this"
                               + " result cannot"
                               + " be repeated as it was. Sign that caller back in, or let Settings"
                               + " repeat it as the caller selected now.");
                syncRerun();
                return;
            }
            if (!selectOrigin(view)) {
                status.setText("✖ The picker could not be moved to " + view.origin.describe()
                               + ", so this was not repeated — it would have run as somebody else.");
                syncRerun();
                return;
            }
        }
        // The VALUES are repeated in BOTH modes, and that is not an oversight. Which session asks is a
        // question about whose reach is being measured; what was bound is part of the question itself,
        // and re-opening the dialog would put a different question under the old one's label whichever
        // caller asked it.
        runAll(List.of(new Chosen(view.statement, " · rerun")), view.typedParameters,
               rerunOpensNewTab);
    }

    /**
     * Whether the session a tab was filled by is still the one in that slot.
     *
     * <p>Three parts and not just "is there a session" — the username, the arm and the server are what
     * decide what a read returns, and a slot is only a name over them. The anonymous case has no
     * session to lapse, so it asks a different question: is the window still pointed at the host those
     * rows came from.
     */
    private boolean originStillLive(ResultView view) {
        if (view == null)
            return false;
        SessionCache.Entry held = null;
        if (!view.origin.anonymous() && view.origin.slot() != null) {
            try {
                held = new SessionCache(Path.of("conf"))
                    .load(System.currentTimeMillis(), view.origin.slot());
            } catch (Exception e) {
                return false;   // unreadable means unavailable, which means the button stays dark
            }
        }
        ServerEndpoint endpoint = windowServer();
        return view.origin.isAvailable(held, endpoint == null ? null : endpoint.describe());
    }

    /** Points the picker at the caller a tab came from, so the window never asks behind its own back. */
    private boolean selectOrigin(ResultView view) {
        if (view.origin.server() != null)
            serverBox.setValue(view.origin.server());
        refreshSlots();
        for (Caller caller : slotPicker.getItems()) {
            boolean match = view.origin.anonymous()
                ? caller.anonymous()
                : caller.kind() == Kind.SLOT && caller.live()
                  && caller.name().equals(view.origin.slot());
            if (match) {
                slotPicker.setValue(caller);   // fires the picker's own handler, which does the rest
                return true;
            }
        }
        return false;
    }

    /**
     * Binds one statement's values, asking for them unless a repeat already supplied them.
     *
     * <p>Separated from running because a BATCH must settle every dialog before it allocates a tab or
     * sends anything. Asking between runs would stop a long batch halfway waiting for somebody to come
     * back from lunch, and a cancel on the third would leave two answers on screen from a run the
     * operator had just called off.
     *
     * @return null when it must not run — a refusal, or a dialog the operator cancelled
     */
    /**
     * Whether a statement this window's parser cannot read may be sent anyway, having asked first.
     *
     * <h3>Why ask at all</h3>
     *
     * <p>A statement the parser refuses is refused at the far end too, and the server writes that down:
     * {@code LocalQueryServiceProvider} logs the statement, and a parse failure on PRODUCTION lands among
     * the refusals the read census is built to show. A morning of typos is then a morning of entries that
     * look like a tool being told no, in the one place somebody goes to find out whether a real caller
     * was. Reported from exactly that: statements sent against production left "Unable to resolve
     * reference" lines that perturbed the census.
     *
     * <h3>A question, never a refusal</h3>
     *
     * <p>Cancel is the default and Send anyway is beside it, because this window's domain model is not
     * necessarily the server's. The window is built from current source; production runs the last deploy.
     * A field added since parses here and not there, and a field removed does the reverse — so a tool
     * that refused on its own parse would one day stand between an operator and a statement that works.
     * The same rule the verb classification follows, and for the same reason: nothing decided in this
     * process is authoritative about what the server will do.
     *
     * <h3>What it stays out of</h3>
     *
     * <p>A {@code call} and a transaction command are not DQL and the parser refuses both on sight, so
     * they are let through untouched. The rule lives HERE rather than in each caller: {@code bind} turns
     * them back before the DQL path anyway, but Analyze does not, and a guard whose correctness depends
     * on where it happens to be called from is one that will eventually be called from somewhere else.
     */
    private boolean mayGoUnparsed(String sent, String which) {
        // THE CERTAIN DOUBT FIRST. A statement that does not parse is refused by any server, whatever it
        // names; a statement that parses but names something shut is refused by this one, for this
        // caller. Asking both at once would be two dialogs for one Run, and the first already answers.
        String refusal = parseWarningFor(sent);
        if (refusal != null)
            return unparsedApproval.test(refusal, which);
        List<String> shut = refusedNamesIn(sent);
        if (shut.isEmpty())
            return true;
        return refusedNamesApproval.test(shut, which);
    }

    /**
     * The names in this statement the caller it will run as cannot read - the red ones, found the same
     * way the red is.
     *
     * <h3>The same walk, not a second opinion</h3>
     *
     * <p>Every span comes from {@link DqlColouring#spans} with the same vocabulary and the same root the
     * editor paints with, and each one is put to the SAME two predicates
     * ({@link #refusedToTheRunningCaller}, {@link #refusedColumnToTheRunningCaller}) that decide whether
     * to paint it red. That is deliberate and worth keeping: a warning worked out from its own reading of
     * the statement would eventually name something that is not red, or stay quiet about something that
     * is, and an operator who sees the two disagree stops believing both.
     *
     * <h3>What it stays quiet about</h3>
     *
     * <p>Only SHUT, because only SHUT is red - a root nothing has judged, or one no declaration covers,
     * keeps its ordinary colour under this window's standing rule that an unmeasured thing is not
     * reported as a finding. A watched column is not refused either: the server serves it and notes the
     * read, so it is not red and is not named here.
     *
     * <p>Comments are already blanked by the time a statement reaches this - both callers blank before
     * anything else - so the walk starts outside a block comment on every line and a name mentioned in a
     * comment cannot raise a warning about a statement that never names it.
     */
    List<String> refusedNamesIn(String sent) {
        if (sent == null || sent.isBlank()
            || CallCommand.of(sent) != null || WriteBatch.commandIn(sent) != null)
            return List.of();
        DqlColouring.Vocabulary vocabulary = DqlColouring.Vocabulary.of(KbsDataSource.ID);
        // NO VOCABULARY, NO VERDICT. Same rule as the parse warning: a tool that has not looked is not
        // entitled to tell somebody their statement is wrong.
        if (vocabulary.classNames().isEmpty())
            return List.of();
        String root = DqlColouring.rootClassOf(sent, vocabulary);
        String[] lines = sent.split("\n", -1);
        // ONE PROBLEM, NOT TWO. A class the caller cannot read at all makes every column of it moot, so
        // a statement selecting a staff-only comment FROM a back-office class is told about the class
        // and not about both. The classes are gathered first for exactly that: the column is reached
        // before its owner in "select comment from History", so the question cannot be answered in one
        // pass without reporting the column and then taking it back.
        java.util.Set<String> shutClasses = new java.util.LinkedHashSet<>();
        for (String line : lines)
            for (DqlColouring.Span span : DqlColouring.spans(line, vocabulary, false, root))
                if (span.kind() == DqlColouring.Kind.CLASS
                    && refusedToTheRunningCaller(line.substring(span.start(), span.end())))
                    shutClasses.add(line.substring(span.start(), span.end()));
        List<String> shut = new java.util.ArrayList<>();
        for (String line : lines)
            for (DqlColouring.Span span : DqlColouring.spans(line, vocabulary, false, root)) {
                String text = line.substring(span.start(), span.end());
                if (span.kind() == DqlColouring.Kind.CLASS && shutClasses.contains(text))
                    addOnce(shut, text + " \u2014 this caller's tier does not read it");
                else if (span.kind() == DqlColouring.Kind.FIELD && span.owner() != null
                         && !shutClasses.contains(span.owner())
                         && refusedColumnToTheRunningCaller(span.owner(), text))
                    addOnce(shut, span.owner() + "." + text
                            + " \u2014 a column the server refuses this caller");
            }
        return shut;
    }

    /** Once each, in the order they are written: a class named four times is one thing to be told. */
    private static void addOnce(List<String> into, String line) {
        if (!into.contains(line))
            into.add(line);
    }

    /**
     * What this window would warn about before sending that statement, or null when it would not.
     *
     * <p>Separated from the asking so that the DECISION can be checked without a dialog: a window check
     * runs headless, and a question nobody can answer never returns. See {@link #mayGoUnparsed} for why
     * a call and a transaction command are let past here rather than at each caller.
     */
    String parseWarningFor(String sent) {
        if (CallCommand.of(sent) != null || WriteBatch.commandIn(sent) != null)
            return null;
        return StatementShape.parseRefusal(KbsDataSource.ID, sent);
    }

    /**
     * How the window puts that warning to the operator — the dialog, in use; something that answers
     * without one, in a check.
     *
     * <p>A seam rather than a dialog called directly, because the question worth checking is not whether
     * a box appears: it is whether Run and Analyze HONOUR the answer. A gate that asks and then sends
     * regardless looks exactly like a working one from outside, and no headless check could tell the
     * difference without this.
     */
    java.util.function.BiPredicate<String, String> unparsedApproval = this::askAboutUnparsed;

    /** The same seam for the other question, and for the same reason. */
    java.util.function.BiPredicate<List<String>, String> refusedNamesApproval = this::askAboutRefusedNames;

    /** And for running a recorded statement against a server it was not recorded against. */
    java.util.function.BiPredicate<StatementHistory.Entry, String> elsewhereApproval =
        this::askAboutAnotherServer;

    /**
     * Whether a statement recorded against one server may be run against this window's.
     *
     * <p>Everything this says is a difference the operator is about to accept: a different server, a
     * different caller, and values that will be asked for again. None of it is advice - the window
     * cannot know whether 1857 means the same event on both - so it names the differences and lets the
     * person who does know decide.
     */
    private boolean askAboutAnotherServer(StatementHistory.Entry entry, String mine) {
        Alert ask = anotherServerDialog(entry, mine);
        ButtonType running = goAheadIn(ask);
        ask.initOwner(stage);
        return ask.showAndWait().orElse(ButtonType.CANCEL) == running;
    }

    /**
     * What a cross-server run starts its values from: NONE, whatever the row recorded.
     *
     * <p>Named rather than written as an empty array at the call site because the dialog PROMISES this -
     * it tells the operator the values will be asked for again - and a promise a caller can quietly stop
     * keeping is worse than one never made. The reason is that recorded parameters are ids, and an id
     * names one row on one server and a different row on the other: carrying 1857 from production into
     * a staging statement at the press of a button is the mistake this whole dialog exists to prevent,
     * arriving through the back door.
     */
    private static String[] noCarriedValues(StatementHistory.Entry entry) {
        return new String[0];
    }

    /** Builds it without showing it, so that what it promises can be checked. */
    private Alert anotherServerDialog(StatementHistory.Entry entry, String mine) {
        StringBuilder said = new StringBuilder("Recorded against ").append(entry.server())
            .append(", as ").append(entry.who()).append(".\nThis window is on ").append(mine).append(".");
        StatementShape.Shape shape = StatementShape.of(KbsDataSource.ID, entry.statement());
        if (shape.writes())
            said.append("\n\nIt is a write")
                .append(shape.target() == null ? "" : " on " + shape.target()).append(".");
        said.append("\n\nIt will not be a repeat of what was recorded: it goes to this window's server,"
                    + " as ").append(callerLabel())
            .append(", which is a different session from the one that ran it.");
        if (!entry.parameters().isEmpty())
            said.append("\n\nIts values are asked for again rather than carried across, because an id"
                        + " names one row on one server and another row on the other.");
        if (currentEnvironment() == ServerEnvironment.PRODUCTION)
            said.append("\n\nThis window is on PRODUCTION.");
        Alert ask = themedAlert(Alert.AlertType.CONFIRMATION);
        ask.setHeaderText("That statement ran against another server");
        ask.setContentText(said.toString());
        confirmButtons(ask, "Run here");
        return ask;
    }

    /** The dialog itself: what the parser said, where it was going, and two buttons. */
    private boolean askAboutUnparsed(String refusal, String which) {
        Alert ask = unparsedDialog(refusal, which);
        ButtonType sendAnyway = goAheadIn(ask);
        ask.initOwner(stage);
        return ask.showAndWait().orElse(ButtonType.CANCEL) == sendAnyway;
    }

    /** A confirmation's go-ahead button, which is whichever one is not Cancel. */
    static ButtonType goAheadIn(Alert ask) {
        for (ButtonType each : ask.getButtonTypes())
            if (each != ButtonType.CANCEL)
                return each;
        return null;
    }

    /**
     * Builds it, without showing it - so that what it SAYS can be checked.
     *
     * <p>Separate from the showing because the wording is the whole substance of this dialog: the
     * parser's sentence, which server is about to log it, and which button the return key presses. A
     * check can read all three from the built dialog; none of it is reachable once showAndWait blocks.
     */
    private boolean askAboutRefusedNames(List<String> shut, String which) {
        Alert ask = refusedNamesDialog(shut, which);
        ButtonType sendAnyway = goAheadIn(ask);
        ask.initOwner(stage);
        return ask.showAndWait().orElse(ButtonType.CANCEL) == sendAnyway;
    }

    /**
     * The other dialog: what is red in this statement, and who it is red for.
     *
     * <p>Named for a CALLER, not for the window, because that is what the answer turns on - the same
     * statement is refused as one caller and served as another, and a warning that did not say which
     * would send somebody looking for a fault in their statement. It is the session in the picker, which
     * is the caller Run is about to use.
     */
    private Alert refusedNamesDialog(List<String> shut, String which) {
        StringBuilder names = new StringBuilder();
        // A HANDFUL, NOT A CATALOGUE. A statement naming thirty shut things has one problem, not thirty,
        // and a dialog nobody can read to the end is a dialog nobody reads.
        int shown = Math.min(shut.size(), 6);
        for (int i = 0; i < shown; i++)
            names.append("\n    \u2022 ").append(shut.get(i));
        if (shut.size() > shown)
            names.append("\n    \u2026 and ").append(shut.size() - shown).append(" more");
        return warningDialog("This statement names what this session cannot read",
            "As " + runningCallerDescribed() + ", the server will not serve:" + names
            + "\n\n" + serverNamed() + " will refuse the read and record that refusal.",
            "This window judges that from the declaration built into it and the session in the picker,"
            + " so it can be wrong about this.", which);
    }

    /** The caller a statement will run as, in words a dialog can use. */
    private String runningCallerDescribed() {
        String running = runningCallerName();
        return running == null ? "a signed-out visitor" : running;
    }

    /** What to call the server in a sentence: what is typed in the header, or nothing to point at. */
    private String serverNamed() {
        String typed = serverBox == null ? "" : serverBox.getEditor().getText();
        return typed == null || typed.isBlank() ? "The server it goes to" : typed.strip();
    }

    /**
     * The ending both warnings share: how much weight the server deserves, the admission that this
     * window can be wrong, which statement it was, and the two buttons.
     *
     * <p>One place, because the two dialogs differ only in what they found. When the production sentence
     * was written twice it would have drifted the first time one of them was reworded.
     */
    private Alert warningDialog(String header, String body, String caveat, String which) {
        // UNKNOWN COUNTS AS PRODUCTION, because ServerEnvironment.of already decides it that way: a host
        // it does not recognise is treated as the real one. The louder sentence on a server nobody can
        // place is the right error to make.
        String weight = currentEnvironment() == ServerEnvironment.PRODUCTION
            ? "\n\nThis is PRODUCTION. Its log is where the read census looks for genuine refusals, and"
              + " a statement refused for a typo reads there like one of them."
            : "";
        // The statement's own label ("statement 3 of 9") on its own line, stripped of the separator it
        // wears in the status bar, where it follows other words rather than beginning a line.
        String tail = which == null ? "" : which.strip();
        if (tail.startsWith("\u00b7"))
            tail = tail.substring(1).strip();
        Alert ask = themedAlert(Alert.AlertType.CONFIRMATION);
        ask.setHeaderText(header);
        ask.setContentText(body + weight + "\n\n" + caveat + (tail.isEmpty() ? "" : "\n\n" + tail));
        confirmButtons(ask, "Send anyway");
        return ask;
    }

    /**
     * Two buttons on a dialog that interrupts somebody: Cancel, carrying the return key, and the one
     * that goes ahead beside it.
     *
     * <p>CANCEL IS THE DEFAULT everywhere this is used, because every one of these dialogs interrupts a
     * person who has just pressed something and is waiting for it to happen. The same reflex that opened
     * it lands on the default button, and that button must not be the one that acts.
     */
    private static ButtonType confirmButtons(Alert ask, String goAhead) {
        ButtonType going = new ButtonType(goAhead, ButtonBar.ButtonData.OK_DONE);
        ask.getButtonTypes().setAll(ButtonType.CANCEL, going);
        ask.getDialogPane().setMinWidth(520);
        Node ahead = ask.getDialogPane().lookupButton(going);
        if (ahead instanceof Button button)
            button.setDefaultButton(false);
        Node cancelling = ask.getDialogPane().lookupButton(ButtonType.CANCEL);
        if (cancelling instanceof Button button) {
            button.setDefaultButton(true);
            button.requestFocus();
        }
        return going;
    }

    private Alert unparsedDialog(String refusal, String which) {
        // THE PARSER'S OWN SENTENCE, not a rewording of it. It is the same sentence the server would log,
        // so an operator who sees it here and later reads a log sees one fact twice rather than two.
        return warningDialog("This statement does not parse here",
            refusal + "\n\n" + serverNamed() + " will parse it too, refuse it, and record that refusal.",
            "This window's model is built from current source and may not be the one that server runs,"
            + " so it can be wrong about this.", which);
    }

    private Bound bind(Chosen chosen, String[] preset) {
        String statement = chosen.statement();
        // BLANKED ONCE, and used for the parameter scan as well as for the send. DQL would ignore a
        // comment itself -- every position was measured -- but the server LOGS the statement it is
        // given, and a comment is free text somebody writes while looking at member records. And the
        // scan needs it too: a ":" in "// TODO: check this" reads as a named parameter and opens a
        // dialog asking for one.
        String sent = DqlComments.blank(statement);
        // A TRANSACTION COMMAND TURNS BACK HERE, before the parameter compiler. `begin` is not DQL and
        // compiling it logs a red parse error that says nothing is wrong -- which is both noise and a
        // lie, since nothing is going to be sent.
        WriteBatch.Command command = WriteBatch.commandIn(sent);
        if (command != null)
            return new Bound(statement, sent, new Object[0], null, null, "", chosen.which(), null,
                             command, null);
        // A CALL TURNS BACK HERE TOO, and for the same reason twice over: it is not DQL, so compiling
        // it would print a red parse error about a select nobody wrote, and it is not a write, so the
        // shape classifier would have nothing to say about something that reaches neither door.
        CallCommand call = CallCommand.of(sent);
        if (call != null) {
            if (call.refusal() != null) {
                status.setText("✖ " + call.refusal() + chosen.which());
                return null;
            }
            String[] askedFor = new String[0];
            if (!call.asked().isEmpty()) {
                // A REPEAT DOES NOT ASK -- the same rule the DQL path follows, and for the same
                // reason: the values are the question. A call that bound a credential has no preset
                // to repeat, because nothing was kept, so it lands in the dialog and asks again.
                askedFor = preset != null && preset.length == call.asked().size()
                           ? preset : CallArgumentDialog.ask(stage, call);
                if (askedFor == null)
                    return null;   // cancelled: nothing ran, nothing changed
            }
            List<String> values = call.values(askedFor);
            // WHAT THE WINDOW MAY KEEP, and the one line the credential rule comes down to. `typed` is
            // read by three places that all write it down -- the tab holds it, History records it into
            // conf/statement-history.tsv, and Rerun replays it -- so for a call carrying the cart uuid
            // the answer to all three has to be nothing. Null here is not an omission: it is the
            // window's existing spelling of "this cannot be repeated as it was".
            return new Bound(statement, sent, values.toArray(), null,
                             call.bindsSecret() ? null : askedFor,
                             callNote(call, values), chosen.which(), null, null, call);
        }
        // ASKED BEFORE THE VALUES ARE. A statement the parser cannot read is not improved by filling in
        // its parameters, and a dialog asking for $1 ahead of the one saying the statement is wrong puts
        // two questions in the wrong order. Everything that is not DQL has already turned back above.
        if (!mayGoUnparsed(sent, chosen.which()))
            return null;
        // WHICH DOOR, and it is decided BEFORE the values are asked for. A write goes to the submit
        // endpoint and a read to the query one -- and a write that cannot bind its values is refused on
        // the grounds of how it is WRITTEN, which is known now. Asking for the values first and refusing
        // them afterwards would charge the operator for an answer nothing could use.
        //
        // The classification is this window's convenience alone. The server parses the statement again,
        // on its own, and its judgement is the only one that counts; nothing worked out here travels
        // with the statement.
        StatementShape.Shape shape = StatementShape.of(KbsDataSource.ID, sent);
        if (shape.writes()) {
            // A write binds $1, $2 and nothing else: SubmitArgument carries no parameter names, so a
            // :name here would arrive from the far end as a complaint about bind counts. Said now, by
            // name, before anything has been typed into a dialog for it.
            //
            // The names are SCANNED rather than read off `found` below, and that is the whole point of
            // the scan: `found` comes from a select compiler a write never reaches, so for an update it
            // reports no names however many the statement spells.
            String refusal = DqlSubmitRunner.refusalForStatement(
                sent, !QueryParameters.namesIn(sent).isEmpty());
            if (refusal != null) {
                status.setText("✖ " + refusal + chosen.which());
                return null;
            }
        }
        // Read from the compiler the server itself runs, so what is asked for here is what will be bound
        // there -- and refused before anything is sent when it cannot be: a gap in the numbering binds
        // every later value to the wrong placeholder, which is a query that runs and answers about
        // something else. A WRITE takes the scan instead: see QueryParameters.ofWrite for why asking the
        // compiler about one is asking the single source that cannot see it.
        QueryParameters.Found found = shape.writes() ? QueryParameters.ofWrite(sent)
                                                     : QueryParameters.of(KbsDataSource.ID, sent);
        if (found.problem() != null) {
            status.setText("✖ " + found.problem() + chosen.which());
            return null;
        }
        int needed = found.count();
        Object[] parameters = new Object[needed];
        String[] names = found.isNamed() ? found.names().toArray(new String[0]) : null;
        String bound = "";
        String[] typed = null;
        if (needed > 0) {
            // A REPEAT DOES NOT ASK. The values are the question as much as the statement is -- a
            // plausible number from $1=1963 looks exactly like a plausible number from $1=1964 -- so a
            // Rerun that re-opened the dialog would be inviting a different question under the old
            // one's label. The length is checked because the statement is captured with its values and
            // the two must still agree; if they do not, this falls back to asking rather than binding
            // something it cannot account for.
            typed = preset != null && preset.length == needed
                ? preset
                : ParameterDialog.ask(stage, statement, found, lastParameters.get(statement));
            if (typed == null)
                return null;   // cancelled: nothing ran, nothing changed
            lastParameters.put(statement, typed);
            StringBuilder shown = new StringBuilder();
            for (int i = 0; i < needed; i++) {
                parameters[i] = QueryParameters.asValue(typed[i]);
                shown.append(i == 0 ? " · " : ", ").append(found.label(i)).append('=').append(clip(typed[i]));
            }
            bound = shown.toString();
        }
        return new Bound(statement, sent, parameters, names, typed, bound, chosen.which(), shape,
                         command, null);
    }

    /**
     * One statement with its values settled, waiting for a tab and a turn.
     *
     * @param statement what the operator wrote, comments and all — shown on the strip, and what a Rerun
     *                  repeats, so the tab says what was asked rather than what was transmitted
     * @param sent      the same thing with its comments blanked, which is what reaches the server
     */
    private record Bound(String statement, String sent, Object[] parameters, String[] names,
                         String[] typed, String boundNote, String which,
                         StatementShape.Shape shape, WriteBatch.Command command, CallCommand call) {

        // ONE CONSTRUCTOR, and that is load-bearing rather than tidy. A convenience constructor here
        // gave the record two, and getDeclaredConstructors() does not promise an order: a check that
        // builds a Bound reflectively then passed or threw depending on which one the JVM handed back
        // that run, which reads as a flaky suite and is not one. A call's slot is spelled null at the
        // two places that do not have one.

        /** Whether this changes rows, and so goes to the submit endpoint rather than the query one. */
        boolean writes() {
            return shape != null && shape.writes();
        }
    }

    /**
     * Runs statements in order, each into a tab of its own.
     *
     * <h3>Three phases, and the order of them is the design</h3>
     *
     * <p><b>Bind everything first.</b> Every parameter dialog is answered before a single tab appears or
     * a single statement is sent, so a cancel anywhere means nothing ran and nothing changed — the same
     * promise the single case always made, extended to the batch.
     *
     * <p><b>Then allocate a tab each</b>, before any of them has an answer, so the shape of what is
     * about to happen is on screen from the start. The first follows the ordinary rule, which is what
     * keeps a lone statement behaving exactly as it did — current tab unless it is pinned; the rest each
     * open their own, because that is what "as many results as statements" means.
     *
     * <p><b>Then one thread, in order, on one connection.</b> Sequential rather than parallel on
     * purpose: these are reads against a real database as a real caller, and firing nine at once to save
     * a second is the kind of thing a read-scope tool should not teach anybody to do. A refusal does not
     * stop the rest — each tab carries its own outcome, and "the third one is refused and the others are
     * not" is frequently the whole finding.
     */
    private void runAll(List<Chosen> chosen, String[] preset, boolean intoNewTab) {
        if (chosen.isEmpty())
            return;
        List<Bound> bound = new java.util.ArrayList<>();
        for (Chosen one : chosen) {
            // The preset belongs to a repeat, which is always one statement; a batch asks for its own.
            Bound ready = bind(one, chosen.size() == 1 ? preset : null);
            if (ready == null)
                return;
            bound.add(ready);
        }
        setRunning(true);
        String ranAs = callerLabel();
        List<ResultView> views = new java.util.ArrayList<>();
        for (int i = 0; i < bound.size(); i++) {
            // The Settings answer to "beside it or on top of it" goes IN to the rule rather than round
            // it, so a pinned tab is never overwritten -- see ResultRules.opensNewTab.
            ResultView view = i == 0 ? targetView(intoNewTab) : addView();
            view.statement = bound.get(i).statement();
            view.statementIsExecutable = true;   // this tab may last have held a scenario
            // AND THE PREVIOUS RUN'S RED COMES OFF. A tab is re-used, and showStatement re-colours
            // with whatever predicates are still on the decorator -- so a statement refused as fo left
            // the NEXT statement red for the whole length of its query, which is precisely while it is
            // a prediction, and cleared it when the answer landed, which is when it would have been
            // evidence. Exactly inverted.
            view.markRefusals(name -> false, (owner, field) -> false);
            // NOW, not when Copy is pressed: this is the one moment the picker is guaranteed to name the
            // caller these results come from.
            captureOrigin(view);
            view.typedParameters = bound.get(i).typed();
            view.showStatement(showStatement.isSelected());
            // Its OWN description from the start, so clicking a tab that has not had its turn says so
            // rather than showing whatever the bar last happened to hold. A QUEUED tab counts as running
            // and spins: it is waiting on this batch, and a still arc over "Queued…" would read as a
            // batch that had stalled rather than one that has not reached this statement yet.
            running(view, ranAs, i == 0 ? "running…" : "queued…", i == 0 ? "Running…" : "Queued…");
            views.add(view);
        }
        results.getSelectionModel().select(views.get(0).tab);
        if (bound.size() > 1)
            describe(views.get(0), "Running 1 of " + bound.size() + "…");
        int total = bound.size();
        RowsConsent consent = new RowsConsent();
        Thread worker = new Thread(() -> {
            for (int i = 0; i < total; i++) {
                Bound one = bound.get(i);
                ResultView view = views.get(i);
                int number = i + 1;
                boolean last = number == total;
                if (number > 1)
                    Platform.runLater(() -> {
                        // The tab being filled comes to the front BEFORE it is described, which is what
                        // makes the progress line a statement about this tab rather than about whichever
                        // one the last result happened to leave selected.
                        results.getSelectionModel().select(view.tab);
                        running(view, ranAs, "running…", "Running " + number + " of " + total + "…");
                    });
                // ONE STATEMENT AHEAD OF THE SCREEN AND NO MORE. Without this the thread runs the whole
                // batch while the answers queue up behind the UI -- which is merely untidy until a
                // confirmation appears, and then it is a bug: Alert.showAndWait enters a NESTED EVENT
                // LOOP that goes on processing queued runLater blocks, so every other result arrived
                // while the first dialog was open and stacked a dialog of its own. Nine statements, nine
                // dialogs, each asking a question the operator had already answered underneath.
                //
                // Waiting here cannot deadlock: the FX thread is either idle or inside that nested loop,
                // and both run what is posted. It costs the overlap between drawing one answer and
                // asking for the next, which is microseconds against a network read.
                java.util.concurrent.CountDownLatch applied = new java.util.concurrent.CountDownLatch(1);
                try {
                    Result result = executeBound(one);
                    boolean anonymous = anonymousCaller;
                    Platform.runLater(() -> {
                        answered(view, one, result, ranAs, anonymous, consent);
                        if (last)
                            setRunning(false);
                        applied.countDown();
                    });
                } catch (Exception e) {
                    Platform.runLater(() -> {
                        refused(view, e, ranAs);
                        if (last)
                            setRunning(false);
                        applied.countDown();
                    });
                }
                try {
                    applied.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;   // the window is going; the rest of the batch is nobody's answer now
                }
            }
        }, "kbs-ui-query");
        // A DAEMON, because this now waits on the FX thread. A window closed mid-batch stops processing
        // what was posted to it, and a non-daemon thread parked on that latch would keep the process
        // alive with nothing left to show for it.
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * @param verdictColumn the column whose cells carry a verdict mark and are coloured by it, or -1
     *                      for every ordinary result — which is all of them except a scenario run
     * @param iconColumn    the column whose cells carry the declaration's ICON beside their value, or
     *                      -1 — which is everything but a sweep, because nothing else on screen is a
     *                      measurement the declaration has an expectation about
     * @param icons         what to draw for each row of {@code iconColumn}, by row IDENTITY. A row
     *                      with no entry draws no icon: that is a step the declaration cannot speak
     *                      about, not a step it finds unobjectionable
     */
    private record Result(String[] headers, java.util.List<String[]> rows, String note,
                          int verdictColumn, int iconColumn,
                          java.util.Map<String[], SweptMark> icons, String outcome,
                          Result alternate, boolean rawReading,
                          java.util.List<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> entities,
                          dev.webfx.stack.db.query.cli.DqlEntityTable.Value[][] values, boolean[] numeric,
                          dev.webfx.stack.db.query.cli.DqlEntityEdit edit) {

        /**
         * The same result with nothing to explore -- every reading that is not drawn from entities.
         *
         * <p>A plan, a write receipt, an aggregate: real answers, with no object graph behind them. The
         * explorer reads this as "nothing to walk" and its toggle goes dead, the way Raw does when an
         * answer has only one reading.
         */
        Result(String[] headers, java.util.List<String[]> rows, String note, int verdictColumn,
               int iconColumn, java.util.Map<String[], SweptMark> icons, String outcome,
               Result alternate, boolean rawReading) {
            this(headers, rows, note, verdictColumn, iconColumn, icons, outcome, alternate, rawReading,
                 null, null, null, null);
        }

        /**
         * Whether {@link #headers} are DQL field paths, and not column names or labels.
         *
         * <p>TRUE FOR EXACTLY ONE KIND OF ANSWER: the drawn reading of a read, whose headers come from
         * {@code entities.headers()} and are therefore what the statement asked for — {@code name},
         * {@code country.(name, continent.name)}. Everything else in this window has headers that only
         * LOOK like them. The raw reading's are the server's column names, where {@code id} is a
         * column and not a field; a plan's, a write receipt's and a sweep's are labels this tool wrote
         * ({@code #}, {@code rows changed}). Painting any of those as fields would be a claim about
         * where the words came from, and it would be false.
         *
         * <p>Derived rather than stored because the pair of facts already says it and a third field
         * could disagree with them: entities behind it, and not the raw reading of them.
         */
        boolean fieldHeaders() {
            return entities != null && !rawReading;
        }

        /** The same result, knowing the entities its rows were drawn from. */
        Result withEntities(java.util.List<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> list) {
            return new Result(headers, rows, note, verdictColumn, iconColumn, icons, outcome,
                              alternate, rawReading, list, values, numeric, edit);
        }

        /** The same result, with somewhere to hold changes to the objects behind it. */
        Result withEdit(dev.webfx.stack.db.query.cli.DqlEntityEdit session) {
            return new Result(headers, rows, note, verdictColumn, iconColumn, icons, outcome,
                              alternate, rawReading, entities, values, numeric, session);
        }

        /**
         * Whether this reading can be written to at all.
         *
         * <p>Both halves are needed. A session says the objects are there to write to; field headers
         * say these columns ARE the statement's fields, which is what makes column 2 mean the same
         * thing to the grid and to the session.
         */
        boolean editable() {
            return edit != null && fieldHeaders();
        }

        /** The same result, knowing what each of its cells held before it became a string. */
        Result withValues(dev.webfx.stack.db.query.cli.DqlEntityTable.Value[][] cellValues) {
            return new Result(headers, rows, note, verdictColumn, iconColumn, icons, outcome,
                              alternate, rawReading, entities, cellValues, numeric, edit);
        }

        /** What that cell held, or null where nothing recorded it. */
        dev.webfx.stack.db.query.cli.DqlEntityTable.Value valueAt(int row, int column) {
            return values != null && row >= 0 && row < values.length
                   && column >= 0 && column < values[row].length ? values[row][column] : null;
        }

        /**
         * The same result, knowing which of its columns hold numbers.
         *
         * <p>PER COLUMN, where the marks behind it are per cell, because alignment is a property of
         * the column and not of one cell in it: a column right-aligned in some rows and left in
         * others is a column that looks broken rather than one that looks precise. A column counts
         * only if every value in it is a number -- one text row and the whole column stays left,
         * which is the safe way round, since a number read as text merely sits where text sits.
         */
        Result withNumeric(boolean[] columns) {
            return new Result(headers, rows, note, verdictColumn, iconColumn, icons, outcome,
                              alternate, rawReading, entities, values, columns, edit);
        }

        /** Whether that column holds numbers, and so is read down its last digit. */
        boolean isNumeric(int column) {
            return numeric != null && column >= 0 && column < numeric.length && numeric[column];
        }

        /** Whether any cell of that column is an identity — see DqlEntityTable.Table#isReference. */
        boolean hasReferences(int column) {
            if (values == null)
                return false;
            for (dev.webfx.stack.db.query.cli.DqlEntityTable.Value[] row : values)
                if (column >= 0 && column < row.length && row[column].isReference())
                    return true;
            return false;
        }

        boolean isReference(int row, int column) {
            dev.webfx.stack.db.query.cli.DqlEntityTable.Value value = valueAt(row, column);
            return value != null && value.isReference();
        }

        Result(String[] headers, java.util.List<String[]> rows, String note) {
            this(headers, rows, note, -1);
        }

        Result(String[] headers, java.util.List<String[]> rows, String note, int verdictColumn) {
            this(headers, rows, note, verdictColumn, -1, java.util.Map.of());
        }

        Result(String[] headers, java.util.List<String[]> rows, String note, int verdictColumn,
               int iconColumn, java.util.Map<String[], SweptMark> icons) {
            this(headers, rows, note, verdictColumn, iconColumn, icons, null, null, false);
        }

        /**
         * The same rows rendered the other way, carried alongside rather than recomputed.
         *
         * <p>Both renderings are built from one result set, so the toggle costs a redraw and never a
         * second round trip -- which matters for more than speed: a re-query could answer differently,
         * and then the two views would be of two different moments and comparing them would prove
         * nothing. The pair is what makes the comparison honest.
         */
        Result withAlternate(Result other) {
            return new Result(headers, rows, note, verdictColumn, iconColumn, icons, outcome,
                              other, rawReading, entities, values, numeric, edit);
        }

        /**
         * The same result, marked as the raw reading — <b>and never editable</b>.
         *
         * <p>The session maps a COLUMN to the field the statement asked for, and only the drawn
         * reading's columns are those fields. The raw reading's are what the server sent, join keys
         * and all, so column 2 there is not column 2 here. An edit made against it would be written to
         * whichever field happened to sit at that index — the right shape of value in the wrong
         * column, which is the kind of wrong that looks right in a preview.
         */
        Result asRawReading() {
            return new Result(headers, rows, note, verdictColumn, iconColumn, icons, outcome,
                              alternate, true, entities, values, numeric, null);
        }

        /**
         * A result whose tab title is NOT a row count.
         *
         * <p>"1 row" over a write that changed eleven thousand is the plausible-number-from-the-wrong-
         * place failure in its own small way: the one row is the receipt, not the work. So a write, a
         * buffer and a transaction command each name their own outcome, and everything else -- every
         * read, which is every other result in this window -- leaves it null and is counted as before.
         */
        static Result outcome(String[] headers, java.util.List<String[]> rows, String note,
                              String outcome) {
            return new Result(headers, rows, note, -1, -1, java.util.Map.of(), outcome, null, false);
        }
    }

    /** A bound value, short enough for a status bar. */
    private static String clip(String value) {
        String oneLine = value.replace('\n', ' ').strip();
        return oneLine.length() <= 20 ? oneLine : oneLine.substring(0, 19) + "…";
    }

    /**
     * Writes the editor down, or says why it could not.
     *
     * <p>Reported rather than thrown: this runs from a timer and from the window closing, where there is
     * nobody to catch anything, and a pad that failed to save silently is one somebody finds out about by
     * losing an afternoon's statements.
     */
    private void saveScratchpad() {
        try {
            new Scratchpad(Path.of("conf")).save(statementBox.getText());
        } catch (Exception e) {
            status.setText("✖ The statements could not be saved: " + e.getMessage());
        }
    }

    /** One statement to run, and how to say which one it was. */
    private record Chosen(String statement, String which) {
    }

    /**
     * Which statement Run should run: the selection if there is one, otherwise the one the caret is in.
     *
     * <h3>A selection of several is several statements, not one long one</h3>
     *
     * <p>It used to hand the whole selection over as a single statement, and the server did the only
     * thing it could with it: refused the second {@code select} as a parse error at line 3 column 1.
     * That was the tool telling somebody their SQL was wrong when what was wrong was the tool.
     *
     * <p>With no selection it is still ONE statement — the one the caret is in. The box is a scratchpad,
     * somebody keeps nine statements in it, and Run meaning "run all nine" would be a surprise with a
     * nine-tab blast radius. Selecting them is the way to say you meant all of them.
     *
     * <p>Each carries how to say WHICH one it was, because a tool that picks among several things you
     * wrote and then reports a number is one you have to re-read the screen to trust.
     *
     * @return one per statement to run, in the order they appear; empty when there is nothing to run
     */
    private List<Chosen> chooseStatements() {
        String selected = statementBox.selectedText();
        if (selected != null && !selected.isBlank()) {
            List<StatementBlocks.Block> inSelection = StatementBlocks.all(selected);
            if (inSelection.size() <= 1)
                return List.of(new Chosen(
                    inSelection.isEmpty() ? selected.strip() : inSelection.get(0).text(),
                    " · from the selection"));
            List<Chosen> all = new java.util.ArrayList<>();
            for (int i = 0; i < inSelection.size(); i++)
                all.add(new Chosen(inSelection.get(i).text(),
                                   " · " + (i + 1) + " of " + inSelection.size() + " selected"));
            return all;
        }
        String text = statementBox.getText();
        List<StatementBlocks.Block> blocks = StatementBlocks.all(text);
        StatementBlocks.Block block = StatementBlocks.at(text, statementBox.caretOffset());
        if (block == null)
            return List.of();
        return List.of(new Chosen(block.text(), blocks.size() <= 1 ? ""
            : " · statement " + (blocks.indexOf(block) + 1) + " of " + blocks.size()));
    }

    /**
     * The rows on screen, onto the clipboard, as tab-separated text.
     *
     * <h3>The clipboard and not a file, deliberately</h3>
     *
     * <p>This is what replacing DBeaver actually needs: rows in a spreadsheet. A file would be the obvious
     * thing and is the one choice this tool should not make lightly — a CSV of members on a laptop is
     * personal data OUTSIDE the database, where {@code scripts/gdpr-anonymise} never reaches it and an
     * erasure request can never find it. The clipboard holds it until the next copy, leaves nothing
     * behind, and needs no deletion path because there is nothing to delete. Somebody can still paste it
     * into a file, and that is then their act rather than this tool's.
     *
     * <p>Tab-separated rather than comma: it is what a spreadsheet accepts from a paste. The quoting rules
     * are the same ones the terminal's CSV uses — see {@link DelimitedText} for why a value containing the
     * separator matters more than it sounds.
     *
     * <h3>Asking, when the host is not one we recognise</h3>
     *
     * <p>Staging and local copy without a word. Anything else — production today, a second environment
     * tomorrow — asks once, naming the host and the row count, because the moment data leaves the database
     * is the moment worth a pause. The terminal does the same thing with a flag instead of a dialog, since
     * a prompt there would land in the file somebody redirected into.
     */
    private void copyToClipboard() {
        // THE TAB IN FRONT, not the last thing that ran. Copy sends what is being looked at or it is
        // worse than useless: handing over another caller's rows under the heading of these ones would
        // also run the personal-data question about the wrong result.
        ResultView view = currentView();
        if (view == null)
            return;
        boolean planShown = view.planShown;
        String capturedText = view.capturedText;
        // A PLAN IS WHAT IS ON SCREEN, so a plan is what Copy means. Copying the previous rows here would
        // hand the operator a stale answer under the heading of the one they are looking at — and would
        // run the personal-data question about the wrong thing.
        if (planShown) {
            // A plan carries bound VALUES in clear — Index Cond: (lower(email) = '...') — so it is personal
            // data leaving the database by the same door the rows use, and it asks the same question.
            String host = view.origin.server();
            if (!ServerEndpoint.isRecognisedEnvironment(host) && !confirmCopyPlan(host))
                return;
            javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
            content.putString(capturedText);   // the whole capture, not whichever half has focus
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(content);
            status.setText("Plan copied.");
            return;
        }
        Result result = view.shown;
        if (result == null || result.rows.isEmpty())
            return;
        List<String[]> selected =
            new java.util.ArrayList<>(view.table.getSelectionModel().getSelectedItems());
        List<String[]> rows = selected.isEmpty() ? result.rows : selected;
        String host = view.origin.server();
        if (!ServerEndpoint.isRecognisedEnvironment(host) && !confirmCopy(rows.size(), host))
            return;
        ClipboardContent content = new ClipboardContent();
        content.putString(DelimitedText.render(result.headers, rows, DelimitedText.TAB));
        Clipboard.getSystemClipboard().setContent(content);
        status.setText("Copied " + rows.size() + " row" + (rows.size() == 1 ? "" : "s")
                       + (selected.isEmpty() ? "" : " (the selection)") + " to the clipboard");
    }

    /** Names the host and the count, because "are you sure?" on its own tells nobody anything. */
    private boolean confirmCopyPlan(String host) {
        Alert alert = themedAlert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Copy a plan from " + ServerEndpoint.hostLabel(host));
        alert.setHeaderText("Copy this query plan from " + ServerEndpoint.hostLabel(host) + "?");
        alert.setContentText("A plan prints the values it was run with, and the read scope of the caller it"
            + " was captured for. This host is neither staging nor local, so both are real: anything pasted"
            + " out of here is personal data outside the database, which the anonymiser does not reach and"
            + " an erasure request cannot find.");
        return alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    private boolean confirmCopy(int rowCount, String host) {
        Alert alert = themedAlert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Copy rows from " + ServerEndpoint.hostLabel(host));
        alert.setHeaderText("Copy " + rowCount + " row" + (rowCount == 1 ? "" : "s") + " from "
                            + ServerEndpoint.hostLabel(host) + "?");
        alert.setContentText("This host is neither staging nor local. Anything pasted out of here is"
            + " personal data outside the database: the anonymiser does not reach it and an erasure"
            + " request cannot find it. The clipboard holds it until you copy something else.");
        return alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    /**
     * The cached session the picker is on, or null.
     *
     * <p>One read feeding both the host and the identity, so the two can never describe different
     * sessions — and read when a run STARTS, never at the moment Copy is pressed. Asking later is what
     * this used to do and is wrong once results can be pinned: the picker has moved on by then, and the
     * answer describes a caller the rows did not come from.
     */
    private SessionCache.Entry chosenEntry() {
        try {
            SessionCache cache = new SessionCache(Path.of("conf"));
            String slot = selectedSlot;
            return slot == null
                ? cache.load(System.currentTimeMillis())
                : cache.load(System.currentTimeMillis(), slot);
        } catch (Exception e) {
            // Unreadable means unrecognised, which means Copy asks. The safe direction.
            return null;
        }
    }

    /**
     * Freezes onto the tab who is about to ask and where — before the query starts, because afterwards
     * the picker may have moved.
     *
     * <p><b>The anonymous case is the one that was quietly wrong.</b> A signed-out read goes to the
     * host in the header, but {@code selectedSlot} is null for it, so the old host lookup fell through
     * to {@code cache.load(now)} and answered with the TERMINAL's current slot — an unrelated session
     * that merely happened to be in the file. One window usually talks to one server, so it was right
     * by coincidence rather than by construction, and Copy was weighing its prompt on it. The header is
     * now asked directly, and a header naming nothing leaves the host null, which makes Copy ask.
     */
    private void captureOrigin(ResultView view) {
        if (anonymousCaller) {
            ServerEndpoint endpoint = windowServer();
            view.origin = ResultOrigin.visitor(endpoint == null ? null : endpoint.describe());
            return;
        }
        // A null slot means the window could not say which one it is asking as, which ResultOrigin
        // records as an unknown origin -- never available, so Rerun stays dark rather than guessing.
        view.origin = ResultOrigin.of(selectedSlot, chosenEntry());
    }

    /**
     * One statement, through exactly the path the terminal takes: the cached session restored into client
     * state, a connection to that session's own server, and the entity table where the statement allows it.
     */
    /**
     * The one place a bound statement is routed, and the only place that decides which door it takes.
     *
     * <p>A METHOD and not three lines inside the worker's lambda, because routing a write down the read
     * path is the defect this whole arc has to not have, and a decision buried in a thread body cannot
     * be asked a question. Here it can: a check sets the window anonymous with no server named and gets
     * three different refusals — one naming an anonymous READ, one naming a WRITE with no session, and a
     * {@code begin} that needs no server at all and simply works.
     */
    private Result executeBound(Bound one) throws Exception {
        if (one.call() != null)
            return executeCall(one);
        if (one.command() != null)
            return executeTransactionCommand(one);
        if (one.writes())
            return executeWrite(one);
        return execute(one.sent(), one.parameters(), one.names());
    }

    // -----------------------------------------------------------------------------------------------
    // Writes: what a statement would change, asked before it changes it
    // -----------------------------------------------------------------------------------------------

    /**
     * Asks the FX thread a question from a worker thread, and waits for the answer.
     *
     * <p>The write path needs this because its halves belong to different threads and neither can do
     * the other's work: a preview is a network read and must not run on the FX thread, and a
     * confirmation is a dialog and must not run anywhere else. So the worker runs the read, posts the
     * question and parks until it is answered.
     *
     * <p>It cannot deadlock, for the reason the batch's one-ahead latch already relies on: the FX thread
     * is either idle or inside the nested event loop of a dialog, and both go on running what is posted.
     *
     * <p>A RuntimeException the question throws is re-thrown HERE, on the worker, rather than escaping
     * on the FX thread where nothing is catching anything. That is how {@link WriteBatch}'s refusals —
     * "a transaction is already open", "there is nothing to commit" — reach the tab that asked for them
     * instead of vanishing into an uncaught-exception handler.
     */
    private <T> T askOnFxThread(java.util.function.Supplier<T> question) {
        if (Platform.isFxApplicationThread())
            return question.get();
        java.util.concurrent.atomic.AtomicReference<T> answer =
            new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<RuntimeException> failure =
            new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.CountDownLatch answered = new java.util.concurrent.CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                answer.set(question.get());
            } catch (RuntimeException refused) {
                failure.set(refused);
            } finally {
                answered.countDown();
            }
        });
        try {
            answered.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The window closed before this was answered.");
        }
        if (failure.get() != null)
            throw failure.get();
        return answer.get();
    }

    /**
     * Says what an open transaction is holding, takes no room at all while none is open — and HOLDS the
     * caller for as long as one is.
     *
     * <p>The hold is not tidiness. A buffered write is confirmed on one run and sent on another, so the
     * identity it goes out as is whatever the picker says at commit time; a picker left live between the
     * two is a transaction that can change hands between being approved and being sent. The commit
     * refuses a caller that has moved anyway — this is the half that stops it moving.
     */
    private void syncTransactionLabel() {
        boolean open = writeBatch.isOpen();
        transactionLabel.setText(open ? "⏸ transaction open · " + writeBatch.describeSize()
                                        + " waiting, as " + writeBatch.caller() : "");
        transactionLabel.setVisible(open);
        // MANAGED as well as visible: an invisible label still reserves its width, and a gap that
        // appears for no reason reads as a layout fault rather than as nothing to say.
        transactionLabel.setManaged(open);
        // COMPOSED with the session-wide hold rather than overwriting it, the same way setRunning
        // composes with it: a transaction opened during a scenario must not re-enable the picker when
        // it closes.
        slotPicker.setDisable(sessionBusy || open);
        showCaller();
    }

    /**
     * Who this window would run as right now, as one string — the slot and the server it names.
     *
     * <p>Both halves, because a slot name alone is not an identity: two hosts can offer a slot of the
     * same name, and the thing being guarded against is a write going out as somebody other than the
     * caller whose rows were shown.
     */
    private String identityNow() {
        ServerEndpoint endpoint = windowServer();
        return callerLabel() + " · " + (endpoint == null ? "no server named" : endpoint.host());
    }

    /** Refuses when the caller has moved since the transaction was opened, naming both. */
    private void requireSameCaller(String doing) {
        String opened = writeBatch.caller();
        String now = identityNow();
        if (opened != null && !opened.equals(now))
            throw new IllegalStateException(
                "This transaction was opened as " + opened + " and the window is now " + now + ", so "
                + doing + " would send it as somebody other than the caller its writes were confirmed"
                + " for. Switch back to " + opened + " and try again, or roll it back.");
    }

    /** The cached session this window runs as, or the refusal that says why there is none. */
    private SessionCache.Entry callerEntry() throws java.io.IOException {
        SessionCache cache = new SessionCache(Path.of("conf"));
        String slot = selectedSlot;
        SessionCache.Entry entry = slot == null
            ? cache.load(System.currentTimeMillis())
            : cache.load(System.currentTimeMillis(), slot);
        if (entry == null)
            throw new IllegalStateException(slot == null
                ? "No usable cached session. Sign in with scripts/kbs signin."
                : "Slot '" + slot + "' holds no live session any more — pick another, or sign in again.");
        return entry;
    }

    /** Work that runs on a connection held open as the caller the picker names. */
    private interface OnConnection<T> {
        T run() throws Exception;
    }

    /**
     * Opens one connection as the selected caller, runs the work on it, and closes it.
     *
     * <p>ONE connection for the whole of a write, preview included, and that is the point of the method
     * rather than tidiness: the ids a confirmation shows and the statement that then goes out must be
     * the same session's, or the window is showing one caller's rows and sending another caller's write.
     *
     * <p>The anonymous arm forgets the inherited session for the reason
     * {@link #executeAnonymously} gives at length — a process that has run as somebody holds that
     * session in its client state, and a call issued without clearing it is answered AS THAT PERSON
     * while the screen says "anonymous". A write answered that way would not merely report the wrong
     * number; it would change somebody's rows under a name the operator never chose.
     */
    private <T> T asCaller(OnConnection<T> work) throws Exception {
        if (anonymousCaller) {
            ServerEndpoint endpoint = windowServer();
            if (endpoint == null)
                throw new IllegalStateException("A write with NO session still needs a server to send it"
                    + " to. Name one in the header: a signed-out visitor carries no session, so there is"
                    + " nothing else to read it from.");
            try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(endpoint, timeoutMillis)) {
                CallerSession.forgetInheritedSession();
                return work.run();
            }
        }
        SessionCache.Entry entry = callerEntry();
        ServerEndpoint endpoint = ServerEndpoint.parse(entry.server());
        if (endpoint == null)
            throw new IllegalStateException("The cached session records no usable server.");
        try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(endpoint, timeoutMillis)) {
            CallerSession.restore(entry, timeoutMillis);
            return work.run();
        }
    }

    /**
     * What the preview found, and the two different ways it can come up short.
     *
     * <p>{@code couldNotLook} and {@code cannotRewrite} are separate fields because they are separate
     * answers and the dialog says different things about them: one means the rows are unknown, the other
     * means the rows are KNOWN and the write still cannot be re-aimed at them. One field holding both
     * would read correctly today and be misread by whoever touches it next.
     */
    private record Preview(List<String> ids, String bounded, String couldNotLook, String cannotRewrite) {
    }

    /**
     * The ids of the rows a write would change, read as an ordinary query by the caller sending it.
     *
     * <p>Column ZERO, because Modality DQL prepends the entity's own id to every select list — so the
     * id is column zero of {@code select id from Document} whatever else is asked for.
     */
    private Preview previewOf(Bound one) {
        StatementShape.Shape shape = one.shape();
        WritePreview.Probe probe = WritePreview.probeFor(shape, one.parameters(), one.names());
        if (!probe.isRunnable())
            return new Preview(null, null, probe.refusal(), null);
        List<String> ids;
        try {
            DqlResult rows = new DqlRunner(KbsDataSource.ID, timeoutMillis)
                .run(probe.statement(), probe.parameters(), probe.names());
            ids = new java.util.ArrayList<>(rows.rowCount());
            for (int r = 0; r < rows.rowCount(); r++) {
                Object id = rows.value(r, 0);
                if (id != null)
                    ids.add(String.valueOf(id));
            }
        } catch (Exception refused) {
            // THE PREVIEW BEING REFUSED IS ITSELF A FINDING, and not a reason to stop. The read rules
            // and the write rules are different rules: a caller that may change a row it may not select
            // is exactly the sort of thing this tool exists to find, and it is found by sending the
            // write anyway and seeing what the server does with it.
            return new Preview(null, null, "the rows could not be listed — " + refused.getMessage(),
                               null);
        }
        String cannotRewrite = WritePreview.rewriteRefusal(shape, one.parameters(), one.names());
        String bounded = cannotRewrite != null ? null : WritePreview.boundTo(shape, ids);
        // THE CAP IS NOT A SAFETY LIMIT and must not look like one. A write that would change forty
        // thousand rows is refused by nothing here and may still be sent exactly as written; what is
        // refused is writing forty thousand ids into one statement nobody can read. Said out loud,
        // because an option that silently disappears reads as a tool that has decided something.
        if (bounded == null && cannotRewrite == null && !ids.isEmpty())
            cannotRewrite = "there are " + ids.size() + " of them, more than the "
                            + WritePreview.MOST_IDS_WORTH_LISTING + " this tool will write into one"
                            + " statement — so it can only be sent as you wrote it.";
        return new Preview(ids, bounded, null, cannotRewrite);
    }

    /** What the operator chose to do with a write they have been shown. */
    private enum WriteChoice { CANCELLED, SEND_BOUNDED, SEND_AS_WRITTEN }

    /**
     * Shows a write, what it would change, and what will actually be sent — then asks.
     *
     * <h3>Two ways to send, and both are wanted</h3>
     *
     * <p><b>Bound to the rows just listed</b> is the ordinary one: what was approved is what runs, and a
     * range or a subquery re-evaluated at send time cannot have picked up a row that was not on screen.
     *
     * <p><b>As written</b> is not a fallback. Sending the unbounded statement is how the server's own
     * write rules get measured — whether an unbounded update is refused, whether a subquery crosses a
     * scope — and a tool that quietly re-aimed every write at an id list could never ask that question.
     *
     * <p>CANCEL is the default button, so Enter and Escape both do the same harmless thing. The two send
     * buttons have to be pressed on purpose.
     */
    private WriteChoice confirmWrite(Bound one, Preview preview) {
        StatementShape.Shape shape = one.shape();
        boolean buffering = writeBatch.isOpen();
        int rowCount = preview.ids() == null ? -1 : preview.ids().size();
        StringBuilder said = new StringBuilder();
        said.append("As: ").append(buffering ? writeBatch.caller() : identityNow()).append('\n');
        said.append("\nWhat you typed:\n  ").append(one.statement().strip().replace("\n", "\n  "));
        said.append("\n\n");
        if (rowCount < 0) {
            said.append("The rows it would change could NOT be listed first: ")
                .append(preview.couldNotLook()).append('\n');
        } else if (rowCount == 0) {
            said.append("It matches NO rows. Sending it changes nothing — which is worth knowing, and"
                        + " is sometimes the answer being looked for.\n");
        } else {
            said.append("It would change ").append(rowCount)
                .append(rowCount == 1 ? " row:\n  " : " rows:\n  ");
            said.append(String.join(", ", preview.ids().subList(0, Math.min(rowCount, 40))));
            if (rowCount > 40)
                said.append(", and ").append(rowCount - 40).append(" more");
            said.append('\n');
            if (preview.cannotRewrite() != null)
                said.append('\n').append(preview.cannotRewrite()).append('\n');
        }
        if (preview.bounded() != null)
            said.append("\nBound to exactly those rows, this is what goes out:\n  ")
                .append(preview.bounded());
        else
            said.append("\nWhat goes out is the statement as you wrote it.");
        said.append('\n');
        if (buffering)
            said.append("\nA transaction is open with ").append(writeBatch.describeSize())
                .append(" already waiting. This is ADDED to it and nothing is sent until you commit — so"
                        + " a read between now and then will not see it.\n");
        javafx.scene.control.TextArea detail = new javafx.scene.control.TextArea(said.toString());
        detail.setEditable(false);
        detail.setWrapText(true);
        detail.setPrefRowCount(Math.min(22, 10 + said.toString().split("\n").length / 3));
        detail.setPrefColumnCount(72);
        detail.setStyle("-fx-font-family: 'monospace';");
        Alert alert = themedAlert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(stage);
        alert.setTitle(buffering ? "Add this write to the transaction?" : "Send this write?");
        alert.setHeaderText(shape.verb().name().toLowerCase() + " " + shape.entity()
                            + (rowCount < 0 ? " — rows unknown"
                               : rowCount == 1 ? " — 1 row" : " — " + rowCount + " rows"));
        alert.getDialogPane().setContent(detail);
        ButtonType bounded = preview.bounded() == null ? null
            : new ButtonType((buffering ? "Add, bound to " : "Send, bound to ")
                             + (rowCount == 1 ? "this row" : "these " + rowCount),
                             javafx.scene.control.ButtonBar.ButtonData.OTHER);
        ButtonType asWritten = new ButtonType(buffering ? "Add as written" : "Send as written",
                                              javafx.scene.control.ButtonBar.ButtonData.OTHER);
        ButtonType cancel = new ButtonType("Cancel",
                                           javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(bounded == null
                                      ? List.of(asWritten, cancel)
                                      : List.of(bounded, asWritten, cancel));
        // Cancel is the DEFAULT, so Enter and Escape agree and both do the harmless thing. Everything
        // else on this dialog changes rows in a real database and is meant to be pressed on purpose.
        ((Button) alert.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
        ButtonType answered = alert.showAndWait().orElse(cancel);
        if (answered == bounded)
            return WriteChoice.SEND_BOUNDED;
        return answered == asWritten ? WriteChoice.SEND_AS_WRITTEN : WriteChoice.CANCELLED;
    }

    /**
     * A write: the rows it would change asked first, then the operator's answer, then the send.
     *
     * <p>All three on ONE connection — see {@link #asCaller}. The preview is an ordinary query, run by
     * the same caller, so it is subject to the same read rules as everything else this window asks.
     */
    private Result executeWrite(Bound one) throws Exception {
        return asCaller(() -> {
            Preview preview = previewOf(one);
            WriteChoice choice = askOnFxThread(() -> confirmWrite(one, preview));
            if (choice == WriteChoice.CANCELLED)
                return Result.outcome(new String[]{"not sent"},
                                      List.<String[]>of(new String[]{one.statement().strip()}),
                                      "Cancelled. Nothing was sent.", "not sent");
            boolean rewritten = choice == WriteChoice.SEND_BOUNDED;
            String statement = rewritten ? preview.bounded() : one.sent();
            // The bounded rewrite carries its rows as literal ids, so it binds NOTHING -- which is the
            // whole reason WritePreview refuses to offer it while any value is still bound outside the
            // where. Sent as written, the values are the ones the operator typed.
            Object[] values = rewritten ? new Object[0] : one.parameters();
            String note = rewritten ? " (bound to the rows listed)" : " (as written)";
            if (writeBatch.isOpen()) {
                int waiting = askOnFxThread(() -> {
                    requireSameCaller("buffering this write");
                    writeBatch.add(new WriteBatch.Pending(statement, one.statement(), values, -1));
                    syncTransactionLabel();
                    return writeBatch.size();
                });
                return Result.outcome(new String[]{"waiting to be sent"},
                                      List.<String[]>of(new String[]{statement}),
                                      "Buffered" + note + ": " + waiting
                                      + (waiting == 1 ? " write" : " writes") + " waiting. Nothing has"
                                      + " been sent — commit to send them as one transaction.",
                                      "buffered");
            }
            int changed = new DqlSubmitRunner(KbsDataSource.ID, timeoutMillis).run(statement, values);
            return Result.outcome(new String[]{"rows changed", "sent"},
                                  List.<String[]>of(new String[]{String.valueOf(changed), statement}),
                                  changed + (changed == 1 ? " row changed" : " rows changed") + note
                                  + ". The server ran it in a transaction of its own; it is committed.",
                                  changed + (changed == 1 ? " row changed" : " rows changed"));
        });
    }

    /**
     * {@code begin}, {@code commit} and {@code rollback} — the only three words this window answers
     * itself rather than sending.
     *
     * <h3>What they are, and the two things they are not</h3>
     *
     * <p>A commit sends everything buffered as ONE submit batch, which the server runs in one database
     * transaction and rolls back whole if any statement in it fails. That part is real.
     *
     * <p>A READ between a begin and a commit does not see the pending writes, because nothing has been
     * sent. And a ROLLBACK undoes nothing: it discards statements that never left this window. Both
     * follow from a bus call being stateless, and both are said on screen rather than left to be
     * discovered — each looks exactly like the familiar thing until the moment it matters.
     *
     * <p>Nothing else is recognised. {@code savepoint x} goes to the server as a statement and is
     * refused there, which is the only honest outcome available: a savepoint quietly treated as a no-op
     * would leave the operator believing there is a point to return to.
     */
    // -----------------------------------------------------------------------------------------------
    // Calls: one allow-listed bus operation, asked as the caller the picker is showing
    // -----------------------------------------------------------------------------------------------

    /**
     * Sends one call and shapes what came back into a result.
     *
     * <p>THE FENCE IS BEHIND THIS AND NOT IN IT. {@link CallCommand#of} resolves a name through
     * {@link Endpoints#byName}, which reads the four-item allow-list, so a {@link Bound} carrying a
     * call carries one of the four and this method has nothing left to decide. That is deliberate:
     * the decision lives where it can be asked offline, in a parser a check can mutate without a
     * server, rather than here where testing it means sending something.
     *
     * <p><b>A refusal is thrown, not returned.</b> The window has one red path -- {@link #refused} --
     * and it is the path that marks the tab, records nothing and leaves History untouched. A refusal
     * handed back as a result would be a row, and a row is the one thing in this window that means
     * "somebody could read this".
     */
    private Result executeCall(Bound one) throws Exception {
        CallCommand call = one.call();
        Endpoints.Endpoint endpoint = call.endpoint();
        List<String> values = new ArrayList<>();
        for (Object value : one.parameters())
            values.add(String.valueOf(value));
        Object argument = Endpoints.argumentFor(endpoint, values);
        long timeout = timeoutMillis;
        BusCallRunner.Outcome outcome =
            asCaller(() -> new BusCallRunner(timeout).call(endpoint.address(), argument));
        if (outcome.refused())
            throw new IllegalStateException(outcome.refusal());
        return callResult(endpoint, outcome.reply());
    }

    /**
     * What a call answered, as a table where it has one and as itself where it has not.
     *
     * <p>A bus reply is whatever the endpoint decided to send: a list of objects, one object, a count,
     * a boolean. The note says which, because the difference matters here more than it would in a
     * query tool -- these columns are the SERVER'S choice of what to disclose, not a field list
     * somebody wrote, which is exactly the thing the read-scope work is trying to see.
     */
    private static Result callResult(Endpoints.Endpoint endpoint, Object reply) {
        String note = endpoint.name() + " answered. A bus call, not a query: the server chose these"
                      + " fields — no DQL shaped them, and nothing here can be explored.";
        if (reply instanceof List<?> list) {
            boolean objects = !list.isEmpty();
            for (Object element : list)
                objects &= element instanceof java.util.Map;
            if (objects) {
                // THE UNION OF THE KEYS, in first-seen order, because a reply is not a row set: two
                // objects in one list may carry different fields, and reading the headers off the
                // first would silently drop a column that only later ones have.
                java.util.LinkedHashSet<String> columns = new java.util.LinkedHashSet<>();
                for (Object element : list)
                    for (Object key : ((java.util.Map<?, ?>) element).keySet())
                        columns.add(String.valueOf(key));
                String[] headers = columns.toArray(new String[0]);
                List<String[]> rows = new ArrayList<>();
                for (Object element : list) {
                    java.util.Map<?, ?> object = (java.util.Map<?, ?>) element;
                    String[] row = new String[headers.length];
                    for (int i = 0; i < headers.length; i++)
                        row[i] = cell(object.get(headers[i]));
                    rows.add(row);
                }
                return Result.outcome(headers, rows, note, null);
            }
            List<String[]> rows = new ArrayList<>();
            for (Object element : list)
                rows.add(new String[]{cell(element)});
            return Result.outcome(new String[]{endpoint.name()}, rows, note, null);
        }
        if (reply instanceof java.util.Map<?, ?> object) {
            List<String[]> rows = new ArrayList<>();
            for (java.util.Map.Entry<?, ?> entry : object.entrySet())
                rows.add(new String[]{String.valueOf(entry.getKey()), cell(entry.getValue())});
            return Result.outcome(new String[]{"field", "value"}, rows, note, null);
        }
        // A SCALAR IS STILL AN ANSWER, and it is the shape most of the allow-listed endpoints return. The
        // outcome is spelled rather than counted, because "1 row" would describe a table that is not
        // one and would read as a disclosure of one record.
        return Result.outcome(new String[]{endpoint.name()},
                              List.<String[]>of(new String[]{cell(reply)}), note,
                              reply == null ? "nothing" : "answered");
    }

    /** One value as a cell: a nested object is rendered on one line rather than spread over a table. */
    private static String cell(Object value) {
        if (value == null)
            return "";
        if (value instanceof java.util.Map || value instanceof List)
            return Endpoints.render(value).replace('\n', ' ');
        return String.valueOf(value);
    }

    /**
     * What a call bound, for the strip under its tab — with a credential shown as having been given
     * and not as what was given.
     *
     * <p>The echo is here for the same reason the DQL path has one: a plausible answer from one cart
     * is indistinguishable from a plausible answer from another, so a tab that did not say what it was
     * given would not say what it means. A masked slot still says it was supplied, which is the part
     * that makes the tab readable; the value itself is the part that must not be on screen, in the
     * file History writes, or in anything a Rerun could replay.
     */
    private static String callNote(CallCommand call, List<String> values) {
        List<Endpoints.Argument> wanted = Endpoints.argumentsOf(call.endpoint());
        StringBuilder note = new StringBuilder();
        for (int i = 0; i < values.size() && i < wanted.size(); i++)
            note.append(note.isEmpty() ? " · " : ", ").append(wanted.get(i).label()).append('=')
                .append(wanted.get(i).secret() ? "(given)" : clip(values.get(i)));
        return note.toString();
    }

    private Result executeTransactionCommand(Bound one) throws Exception {
        switch (one.command()) {
            case BEGIN:
                askOnFxThread(() -> {
                    writeBatch.begin(identityNow());
                    syncTransactionLabel();
                    return Boolean.TRUE;
                });
                return Result.outcome(new String[]{"transaction"},
                                      List.<String[]>of(new String[]{"open"}),
                                      "Open. Writes are held here until you commit — and a READ before"
                                      + " then will not see them, because nothing has been sent.",
                                      "transaction open");
            case ROLLBACK: {
                List<WriteBatch.Pending> discarded = askOnFxThread(() -> {
                    List<WriteBatch.Pending> going = writeBatch.rollback();
                    syncTransactionLabel();
                    return going;
                });
                List<String[]> rows = new java.util.ArrayList<>();
                for (WriteBatch.Pending write : discarded)
                    rows.add(new String[]{write.statement()});
                return Result.outcome(new String[]{"discarded, never sent"}, rows,
                                      discarded.size() + (discarded.size() == 1 ? " write" : " writes")
                                      + " discarded. Nothing was undone: nothing had been sent.",
                                      "rolled back");
            }
            default:
                return commitTransaction();
        }
    }

    /** Sends what the transaction buffered, as one batch the server runs as one transaction. */
    private Result commitTransaction() throws Exception {
        List<WriteBatch.Pending> sending = askOnFxThread(() -> {
            // BEFORE the drain, so a refused commit leaves the transaction intact and the operator can
            // switch back to the caller it was opened as. Draining first would discard the buffer to
            // punish a mistake the window itself allowed.
            requireSameCaller("committing it");
            List<WriteBatch.Pending> going = writeBatch.commit();
            syncTransactionLabel();
            return going;
        });
        return asCaller(() -> {
            int[] changed = new DqlSubmitRunner(KbsDataSource.ID, timeoutMillis).runBatch(sending);
            List<String[]> rows = new java.util.ArrayList<>();
            int total = 0;
            for (int i = 0; i < sending.size(); i++) {
                int count = i < changed.length ? changed[i] : 0;
                total += count;
                rows.add(new String[]{String.valueOf(i + 1), String.valueOf(count),
                                      sending.get(i).statement()});
            }
            return Result.outcome(new String[]{"#", "rows changed", "statement"}, rows,
                                  "Committed: " + sending.size()
                                  + (sending.size() == 1 ? " statement, " : " statements, ") + total
                                  + (total == 1 ? " row changed" : " rows changed")
                                  + " — one transaction, all of it or none of it.",
                                  total + (total == 1 ? " row changed" : " rows changed"));
        });
    }

    private Result execute(String statement, Object[] parameters, String[] names) throws Exception {
        if (anonymousCaller)
            return executeAnonymously(statement, parameters, names);
        // ONE place the session is loaded, shared with the write path: a read and a write that disagreed
        // about which slot they run as would be this window's one unforgivable bug, in a form where the
        // rows on screen were read as one caller and the change was made by another.
        SessionCache.Entry entry = callerEntry();
        ServerEndpoint endpoint = ServerEndpoint.parse(entry.server());
        if (endpoint == null)
            throw new IllegalStateException("The cached session records no usable server.");
        try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(endpoint, timeoutMillis)) {
            CallerSession.restore(entry, timeoutMillis);
            // READ ONCE, into a local, and handed to both. The runner tells the server which shape to
            // answer in and the table compiles the same statement to find out which column is which;
            // if an operator presses the toggle while this is in flight and the two read it separately,
            // the mapping lands on the wrong columns and the table draws wrong values saying nothing.
            // DqlRunner's javadoc names this as the cost of the flag no longer being a constant.
            boolean claimsRuntime = useDqlRuntime;
            DqlResult result = new DqlRunner(org.kadampabookings.kbs.cli.config.KbsDataSource.ID,
                                             timeoutMillis, claimsRuntime)
                .run(statement, parameters, names);
            DqlEntityTable.Table entities = DqlEntityTable.of(
                org.kadampabookings.kbs.cli.config.KbsDataSource.ID, statement, result.queryResult(),
                claimsRuntime);
            return bothReadings(result, statement, entities, claimsRuntime, "");
        }
    }

    private void show(ResultView view, Result result) {
        TableView<String[]> table = view.table;
        table.getColumns().clear();
        table.getItems().clear();
        // WHERE EACH ROW SITS IN THE ANSWER, by identity, built once. A TableView sorts its items
        // list IN PLACE, so after a header click a cell's index is a position in the order somebody
        // clicked and the answer's rows are still in the order they arrived. iconCell has been keyed
        // this way all along; valueCell was not, and a cell edited in a sorted grid wrote the typed
        // value to whichever entity happened to sit at that index — the right value, in the cell it
        // was typed into, on the wrong row of the database. The same index also chose the colour and
        // the group drawn, so a sorted grid mis-drew those too.
        java.util.Map<String[], Integer> rowIndex = new java.util.IdentityHashMap<>();
        for (int r = 0; r < result.rows.size(); r++)
            rowIndex.put(result.rows.get(r), r);
        List<TableColumn<String[], String>> columns = new java.util.ArrayList<>();
        for (int c = 0; c < result.headers.length; c++) {
            int index = c;
            TableColumn<String[], String> column = new TableColumn<>(result.headers[c]);
            column.setCellValueFactory(features -> new SimpleStringProperty(
                index < features.getValue().length ? features.getValue()[index] : ""));
            boolean coloured = index == result.verdictColumn();
            // THE VERDICT COLUMN KEEPS ITS OWN CELL, because its colour is a measurement and not a
            // kind: red and green there mean the answer disagreed with the declaration, which is a
            // different thing from what valueCell's two colours say. Everything else in a result grid
            // is either an identity or a value, and one cell draws both.
            column.setCellFactory(index == result.iconColumn()
                ? ignored -> iconCell(result)
                : coloured ? ignored -> readableCell(true)
                : ignored -> valueCell(view, result, index, rowIndex));
            // THE ICON IS WIDTH TOO. preferredWidth measures the text alone, so the column that gained
            // a glyph asks for exactly what it asked for before and the widest number in it is then the
            // one that gets truncated — the "49,6…" failure, in the column the icon was added to help
            // read. The glyph plus its gap is a constant, so it is added as one.
            // PER COLUMN, because that is the grain at which the question has an answer: `name` can
            // be written to and `price_balance` cannot, in the same grid.
            column.setEditable(result.editable() && result.edit().editable(index));
            column.setPrefWidth(preferredWidth(result.headers[c], result.rows, c)
                                + (index == result.iconColumn() ? VisibilityMark.SIZE + 6 : 0));
            columns.add(column);
        }
        // ADDED TOGETHER, not one at a time. A constrained policy runs on every change to the column list,
        // so adding them in a loop stretches the first column to fill the whole table and leaves each
        // later one whatever remains: 'name' took 744px of 836 and 'country.name' got 90, below the 122 it
        // had asked for, with every value truncated to "Unit...". Added in one go the same policy divides
        // the width in the ratio the columns asked for — 614 and 220. Measured both ways.
        table.getColumns().addAll(columns);
        // JavaFX asks the TABLE before it asks the column, so a column that says it is editable in a
        // table that does not is a column nobody can type in.
        table.setEditable(result.editable());
        table.getItems().addAll(result.rows);
        view.shown = result;
        // AFTER shown is set, because that is what says whether these headers are fields at all.
        paintHeaders(view);
        // The pair travels WITH the result, so a tab that has no second reading cannot inherit one from
        // whatever was in this tab before: every path through here sets it, and most set it to null.
        view.alternate = result.alternate();
        // The objects, not just the strings drawn from them. Set on EVERY path through here for the
        // reason the line above gives: a tab that kept the previous answer's store would open a tree of
        // one answer's entities underneath another answer's rows.
        view.entities = result.entities();
        // AFTER shown is set, because the strip describes what this tab is holding. A redraw -- the
        // Raw toggle, a theme flip -- must not be what takes a pending change off the screen.
        syncEditStrip(view);
        syncShapes(view);
        // THE PREFERENCE IS APPLIED HERE, where every answer passes, rather than where answers are
        // built: a plan and a write receipt come through too, and both have nothing to walk, so the
        // same line that honours the preference is the one that declines to for them.
        if (preferExplorer && !view.treeShown && !treeShape.isDisabled())
            showExplorer(view);
        copy.setDisable(!view.hasSomethingToCopy());
    }

    /**
     * Both readings of one answer, paired so the Raw toggle can swap them.
     *
     * <p>ONE METHOD FOR BOTH PATHS, which is the point of it existing. A signed-in read and an
     * anonymous one differ in who asks, not in what an answer is -- and when they each built their own
     * result, only one of them grew the second reading and nothing said the other had not.
     *
     * <p>The raw one is not a fallback. What the server SENT and what a client MAKES of it are
     * different questions, and the toggle is how the second is checked against the first; where there
     * is nothing to map -- an aggregate is not an entity -- there is one reading and the toggle says so
     * by going dead.
     *
     * @param how what to add to both notes about who asked, or "" -- a reading that does not say it was
     *            read with no session is a row count somebody will misattribute
     */
    /**
     * Which of the drawn reading's columns hold nothing but numbers.
     *
     * <p>A column qualifies only when every value in it is one and at least one value is there. The
     * asymmetry is deliberate: a number drawn as text merely sits where text sits, while a text
     * column drawn as numbers claims that postcodes and part numbers are quantities.
     */
    private static boolean[] numericColumns(DqlEntityTable.Table entities) {
        String[][] cells = entities.cells();
        int columns = entities.headers().length;
        boolean[] numeric = new boolean[columns];
        for (int c = 0; c < columns; c++) {
            boolean any = false, all = true;
            for (int r = 0; r < cells.length && all; r++) {
                if (c >= cells[r].length || cells[r][c].isEmpty())
                    continue;                         // a null says nothing about the column's kind
                any = true;
                all = entities.isNumber(r, c);
            }
            numeric[c] = any && all;
        }
        return numeric;
    }

    private Result bothReadings(DqlResult result, String statement, DqlEntityTable.Table entities,
                                boolean claimsRuntime, String how) {
        int columns = result.columnCount();
        String[] headers = new String[columns];
        for (int c = 0; c < columns; c++)
            headers[c] = result.columnName(c);
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        // THE RAW READING HAS ITS OWN TYPES, and they are not the drawn reading's: `id` arrives from
        // the server as a number here and as an identity there, so each reading answers the question
        // from what IT was handed rather than one borrowing the other's answer.
        boolean[] rawNumeric = new boolean[columns];
        java.util.Arrays.fill(rawNumeric, columns == 0 ? false : true);
        boolean[] anyValue = new boolean[columns];
        for (int r = 0; r < result.rowCount(); r++) {
            String[] row = new String[columns];
            for (int c = 0; c < columns; c++) {
                Object value = result.value(r, c);
                if (value != null) {
                    anyValue[c] = true;
                    if (!(value instanceof Number))
                        rawNumeric[c] = false;
                }
                row[c] = String.valueOf(value);
            }
            rows.add(row);
        }
        for (int c = 0; c < columns; c++)
            rawNumeric[c] = rawNumeric[c] && anyValue[c];   // an empty column is not a numeric one
        // STAMPED when it is on, because a mode that changes what the server compiles must not be
        // invisible on the answer it produced: it is remembered across restarts, so the operator
        // reading a result need not be the one who chose it. Off is left unsaid -- it is the tool's
        // ordinary state, and a note that said so on every result would be noise nobody reads.
        String mode = claimsRuntime ? " · DQL runtime" : "";
        Result raw = new Result(headers, rows,
                                result.rowCount() + " rows, raw result set" + how + mode)
            .asRawReading()
            .withNumeric(rawNumeric);
        if (entities == null)
            // An aggregate is not an entity, and a table quietly drawn the other way answers a
            // question nobody asked. There is nothing to toggle to, and the toggle says so.
            return raw;
        // THE SAME GRAPH on both, because it belongs to the ANSWER and not to either reading of it.
        // The raw reading shows the columns the server sent; the objects those columns were mapped into
        // are no less behind it, and an explorer that went dead when the operator pressed Raw would be
        // saying the entities had gone somewhere.
        return new Result(entities.headers(), java.util.List.of(entities.cells()),
                          result.rowCount() + " rows, as a client draws them" + how + mode)
            .withValues(entities.values())
            .withNumeric(numericColumns(entities))
            .withAlternate(raw.withEntities(dev.webfx.stack.db.query.cli.DqlEntityTree.rootsOf(entities)))
            .withEntities(dev.webfx.stack.db.query.cli.DqlEntityTree.rootsOf(entities))
            // ON THE DRAWN READING ONLY. See asRawReading: the session speaks in the statement's
            // fields, and only these columns are those fields.
            .withEdit(dev.webfx.stack.db.query.cli.DqlEntityEdit.of(
                org.kadampabookings.kbs.cli.config.KbsDataSource.ID, statement, entities));
    }

    /**
     * The reading a new answer opens with: whichever the operator last chose, where this answer has
     * both to choose from.
     *
     * <p>Swapped here rather than consulted later, so that everything downstream — the note, the
     * button, Copy — is handed one answer in one state and none of them can disagree about which.
     *
     * <p>An answer with only one reading is returned untouched. A preference cannot conjure a drawn
     * table for an aggregate, and the button will say so by being disabled.
     */
    private Result asPreferred(Result result) {
        return preferRawReading && !result.rawReading() && result.alternate() != null
            ? result.alternate().withAlternate(result) : result;
    }

    /**
     * Ticks or unticks the raw reading, from the menu on the table.
     *
     * <p>On a tab with nothing in it the swap has nothing to swap, so the tick is recorded as the
     * preference for the next answer instead — the same thing a segment does on an empty tab, for the
     * same reason: a click there is about what comes next.
     */
    private void toggleRawReading() {
        ResultView view = currentView();
        if (view == null || view.planShown) {
            syncShapes(view);
            return;
        }
        if (view.shown == null) {
            // THE PREFERENCE FLIPS, rather than being read back off the tick. Selection is not the
            // operator's to set here -- it follows state, as buildShapeChoice says of the segments --
            // and a handler that asks the widget what it now holds is reading its own echo. It also
            // does not work: syncShapes rewrites the tick from this field on the way out, so reading
            // the tick to decide the field left both at false and the click did nothing.
            preferRawReading = !preferRawReading;
            layout.saveRawReading(preferRawReading);
            syncShapes(view);
            return;
        }
        if (view.alternate == null) {   // an aggregate has one reading and no other to offer
            syncShapes(view);
            return;
        }
        swapReading(view);
        // LEAVING THE GRAPH IS NOT THIS BUTTON'S JOB, and it has none to leave: this menu lives on the
        // table, so it cannot be opened while the tree is in front.
        syncShapes(view);
    }

    /**
     * Swaps the reading on screen for the other one, from rows already in hand.
     *
     * <p>The pair is swapped rather than rebuilt: what is shown becomes the alternate and the alternate
     * becomes what is shown, so this round-trips indefinitely without going near the server. The note
     * is rewritten with it, because a bar still reading "as a client draws them" over the raw columns
     * would be the plausible-text-from-the-wrong-place failure this window is arranged against.
     */
    private void swapReading(ResultView view) {
        Result other = view.alternate.withAlternate(view.shown);
        show(view, other);
        describe(view, other.note + view.noteSuffix);
        // The operator just said which reading they want. Remembered for the next answer and the next
        // window, for the reason the field's javadoc gives.
        preferRawReading = other.rawReading();
        layout.saveRawReading(preferRawReading);
    }

    /**
     * A tree line that grows its children the first time it is opened, and not before.
     *
     * <p>The laziness is {@link dev.webfx.stack.db.query.cli.DqlEntityTree.Node}'s -- this only asks
     * at the moment the operator opens a line, which is what keeps a cyclic graph finite on screen.
     */
    private static final class LazyTwig extends TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> {

        private boolean grown;

        LazyTwig(dev.webfx.stack.db.query.cli.DqlEntityTree.Node node) {
            super(node);
        }

        @Override
        public boolean isLeaf() {
            // Answered without building anything, so the arrow appears only where there is something
            // behind it -- never on a link whose far end holds no field this query loaded.
            return !getValue().expandable();
        }

        @Override
        public javafx.collections.ObservableList<TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node>> getChildren() {
            if (!grown) {
                grown = true;
                java.util.List<TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node>> twigs =
                    new ArrayList<>();
                for (dev.webfx.stack.db.query.cli.DqlEntityTree.Node child : getValue().children())
                    twigs.add(new LazyTwig(child));
                super.getChildren().setAll(twigs);
            }
            return super.getChildren();
        }
    }

    /**
     * The two columns, built once per tab.
     *
     * <p>Two and not one, so that a value keeps its own column however long it is. This database holds
     * free text, and a field name written as {@code comment: 'the whole of a complaint'} drags its line
     * so wide that the indentation around it -- which is the only thing saying what belongs to what --
     * stops being readable. In a column of its own it truncates at the column's edge and the shape of
     * the tree survives.
     */
    /**
     * Which row of the answer this line of the graph hangs under.
     *
     * <p>A path is relative to a ROW — {@code country.name} is this row's country's name — so a line
     * cannot be written to without knowing which root it descends from. Walked up rather than carried
     * down: a node is built lazily as somebody opens it, and a row index stored in it would be one
     * more thing that could be stale.
     */
    private static int rowOf(TreeTableCell<dev.webfx.stack.db.query.cli.DqlEntityTree.Node, dev.webfx.stack.db.query.cli.DqlEntityTree.Node> cell) {
        javafx.scene.control.TreeTableRow<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> line = cell.getTreeTableRow();
        TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> item = line == null ? null : line.getTreeItem();
        TreeTableView<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> tree = cell.getTreeTableView();
        TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> root = tree == null ? null : tree.getRoot();
        if (item == null || root == null)
            return -1;
        while (item.getParent() != null && item.getParent() != root)
            item = item.getParent();
        return root.getChildren().indexOf(item);
    }

    /** What this line of the graph reads now — the grid's rule, reached by path. */
    private static String treeReads(ResultView view, TreeTableCell<dev.webfx.stack.db.query.cli.DqlEntityTree.Node, dev.webfx.stack.db.query.cli.DqlEntityTree.Node> cell,
                                    dev.webfx.stack.db.query.cli.DqlEntityTree.Node twig) {
        dev.webfx.stack.db.query.cli.DqlEntityEdit session = sessionOf(view.shown);
        if (session == null || twig == null)
            return twig == null ? null : twig.value();
        int row = rowOf(cell);
        String changed = row < 0 ? null : session.changedText(row, twig.path());
        return changed != null ? changed : twig.value();
    }

    /** Whether this line of the graph is one of the changes waiting to be sent. */
    private static boolean waitingHere(ResultView view, TreeTableCell<dev.webfx.stack.db.query.cli.DqlEntityTree.Node, dev.webfx.stack.db.query.cli.DqlEntityTree.Node> cell,
                                       dev.webfx.stack.db.query.cli.DqlEntityTree.Node twig) {
        dev.webfx.stack.db.query.cli.DqlEntityEdit session = sessionOf(view.shown);
        int row = session == null || twig == null ? -1 : rowOf(cell);
        return row >= 0 && session.hasChanges() && session.waiting(row, twig.path());
    }

    private void dressExplorer(ResultView view) {
        TreeTableColumn<dev.webfx.stack.db.query.cli.DqlEntityTree.Node, dev.webfx.stack.db.query.cli.DqlEntityTree.Node> field = new TreeTableColumn<>("field");
        field.setCellValueFactory(cell ->
            new javafx.beans.property.ReadOnlyObjectWrapper<>(cell.getValue().getValue()));
        field.setCellFactory(column -> new TreeTableCell<>() {
            @Override
            protected void updateItem(dev.webfx.stack.db.query.cli.DqlEntityTree.Node twig, boolean empty) {
                super.updateItem(twig, empty);
                boolean nothing = empty || twig == null;
                boolean leadsSomewhere = !nothing && twig.link();
                // `country · Country 77`: the field and what it leads to, as one fact, in the column
                // where the question "what is this line" is answered. The value column then has only
                // one job -- what is INSIDE the thing -- instead of naming it and describing it at once.
                setGraphic(leadsSomewhere ? named(twig) : null);
                setText(nothing || leadsSomewhere ? null : twig.label());
                // THE EDITOR'S OWN PALETTE, so a name means the same thing wherever it is written. A
                // row is named by its class and takes the class colour; a field takes the field one.
                // Reading `country` here and `country` in the statement above should not feel like
                // reading two different kinds of word.
                Theme.Syntax palette = Theme.syntax();
                setTextFill(nothing ? Theme.INK.get() : twig.row() ? palette.entity() : palette.field());
                // BOLD for the reason DqlSyntaxDecorator gives: a thin stroke never reaches its own
                // colour. ITALIC, not grey, for a field nobody named -- it is the most interesting
                // line in the tree (the query fetched more than it asked for: a foreign key the join
                // needed, or a display group, which is how special-category fields reach a client that
                // only asked for a name), and dimming it would have taken away the colour that says
                // what kind of name it is in order to say that.
                setStyle(nothing || leadsSomewhere ? null
                         : "-fx-font-weight: bold;" + (twig.asked() ? "" : " -fx-font-style: italic;"));
                setTooltip(nothing || twig.asked() ? null
                    : new Tooltip("The statement did not name this field. It was loaded anyway — with"
                                  + " the foreign key a join needs, or with the class's display group."));
            }
        });
        field.setPrefWidth(300);
        TreeTableColumn<dev.webfx.stack.db.query.cli.DqlEntityTree.Node, dev.webfx.stack.db.query.cli.DqlEntityTree.Node> value = new TreeTableColumn<>("value");
        value.setCellValueFactory(cell ->
            new javafx.beans.property.ReadOnlyObjectWrapper<>(cell.getValue().getValue()));
        value.setCellFactory(column -> new TreeTableCell<>() {

            /** Whether what is on this line is a value somebody may type over. */
            private boolean writable() {
                dev.webfx.stack.db.query.cli.DqlEntityTree.Node twig = getItem();
                Result result = view.shown;
                // NOT AN OBJECT: a row and a link are drawn as the things they name, and typing a new
                // key over one would be re-pointing a link rather than correcting a value.
                return twig != null && !twig.row() && !twig.link()
                       && result != null && result.editable()
                       && result.edit().editable(twig.path());
            }

            @Override
            protected void updateItem(dev.webfx.stack.db.query.cli.DqlEntityTree.Node twig, boolean empty) {
                super.updateItem(twig, empty);
                // LEAVE AN OPEN EDITOR ALONE, as the grid does: a redraw must not take the control
                // out from under the hand using it, nor write the old reading back over it.
                if (isEditing())
                    return;
                boolean nothing = empty || twig == null;
                boolean object = !nothing && (twig.row() || twig.link());
                // A LEAF THAT HOLDS A FLAG IS A BOX, the one the grid draws, for the grid's reasons.
                // Only a leaf: a preview is a line of text with several values on it, and a box
                // cannot sit inside a sentence -- `asksForPassport: ☐, name: 'Le Mans'` reads worse
                // than the word does. So an object keeps its preview and spells its flags out.
                //
                // NOT CENTRED, where the grid centres. There, a column of boxes IS a column and reads
                // as one; here every line holds a different field, so a box floating in the middle of
                // a wide value column would be the one value that had drifted away from its name.
                boolean flag = !nothing && !object && twig.isBoolean();
                // AN OBJECT PREVIEWS ITSELF, in parts, because a preview is made of the same two kinds
                // of name the rest of this window colours: fields and classes. Written as one flat
                // string it would be the only place where `name` stopped looking like a field.
                setGraphic(object ? preview(view, rowOf(this), twig)
                           : flag ? tick(treeReads(view, this, twig), !writable() ? null : set -> {
                               Result holding = view.shown;
                               if (holding != null && holding.editable())
                                   applyEdit(view, holding, rowOf(this), twig.path(),
                                             String.valueOf(set));
                               updateItem(getItem(), isEmpty());
                           })
                           : null);
                setText(object || flag || nothing ? null : treeReads(view, this, twig));
                // A value that NAMES an entity is written as one, in the class colour: `Country 77` is
                // not a string that happens to start with a word. An empty answer is dimmed, because
                // 'null' is a word and would otherwise read like a value somebody stored.
                //
                // EVERYTHING ELSE IS A VALUE, and is written the way the grid writes one: Theme.plain
                // and bold. These two views show the same answer, and a value that is white in the
                // table and grey in the tree says the tree is showing something lesser. It is not —
                // it is the same row, opened up. The ink was INK (#C8C8C8 in the dark theme) because
                // this cell predates plain() being settled on, and the grid moved without it.
                Theme.Syntax palette = Theme.syntax();
                setTextFill(nothing ? Theme.INK.get()
                            : twig.link() ? palette.entity()
                            : twig.empty() ? Theme.EXPIRED.get() : Theme.plain());
                // WEIGHT FOR EVERY VALUE, not only for a link, and unconditionally as in the grid:
                // colour is what distinguishes the kinds of value here, so weight is free to be the
                // one constant. A dimmed 'null' stays dimmed; it is the ink that says so.
                String weight = "-fx-font-weight: bold;";
                setStyle(nothing ? null : weight);
                // The grid's wash, for the grid's reason, on the same change seen from the other side
                // — APPENDED to the weight, not put in its place. Replacing the style here un-bolded
                // the one cell in the tree that most needs to look like the value it is holding.
                if (!nothing && waitingHere(view, this, twig))
                    setStyle(weight + " -fx-background-color: " + Theme.pendingCell() + ";");
            }

            @Override
            public void startEdit() {
                if (!writable() || isEmpty())
                    return;
                super.startEdit();
                if (!isEditing())
                    return;
                dev.webfx.stack.db.query.cli.DqlEntityTree.Node twig = getItem();
                if (twig != null && twig.isBoolean()) {
                    // THE SAME BOX, as in the grid: a flag opened for editing must not ask for the
                    // words "true" or "false" when the line is already drawing the thing itself.
                    javafx.scene.control.CheckBox flag = new javafx.scene.control.CheckBox();
                    flag.setSelected(Boolean.parseBoolean(treeReads(view, this, twig)));
                    flag.setFocusTraversable(false);
                    flag.setOnAction(fired -> {
                        Result holding = view.shown;
                        if (holding != null && holding.editable())
                            applyEdit(view, holding, rowOf(this), twig.path(),
                                      String.valueOf(flag.isSelected()));
                        super.commitEdit(twig);
                        updateItem(getItem(), isEmpty());
                    });
                    flag.setOnKeyPressed(key -> {
                        if (key.getCode() == javafx.scene.input.KeyCode.ESCAPE
                            || key.getCode() == javafx.scene.input.KeyCode.ENTER)
                            cancelEdit();
                    });
                    setText(null);
                    setGraphic(flag);
                    flag.requestFocus();
                    return;
                }
                if (twig != null && twig.isDate()) {
                    // THE SAME CALENDAR THE GRID OPENS, for the same field, so that editing a date here
                    // and editing one there are the same act.
                    //
                    // Its editor IS a text field, so it goes into `typing` and commitEdit below reads
                    // what was typed exactly as it does for a plain box - including a spelling the
                    // parser will refuse, which is what puts the reason on the status line instead of
                    // silently emptying the field.
                    javafx.scene.control.DatePicker calendar = new javafx.scene.control.DatePicker();
                    calendar.setConverter(isoDates());
                    calendar.getEditor().setText(getText() == null ? "" : getText());
                    calendar.setOnAction(fired -> commitEdit(getItem()));
                    calendar.setOnKeyPressed(key -> {
                        if (key.getCode() == javafx.scene.input.KeyCode.ESCAPE)
                            cancelEdit();
                    });
                    typing = calendar.getEditor();
                    setText(null);
                    setGraphic(calendar);
                    calendar.getEditor().selectAll();
                    calendar.getEditor().requestFocus();
                    return;
                }
                javafx.scene.control.TextField box = new javafx.scene.control.TextField(
                    getText() == null ? "" : getText());
                box.setOnAction(fired -> commitEdit(getItem()));
                box.setOnKeyPressed(key -> {
                    if (key.getCode() == javafx.scene.input.KeyCode.ESCAPE)
                        cancelEdit();
                });
                typing = box;
                setText(null);
                setGraphic(box);
                box.selectAll();
                box.requestFocus();
            }

            @Override
            public void cancelEdit() {
                super.cancelEdit();
                typing = null;
                updateItem(getItem(), isEmpty());
            }

            /**
             * Writes what is in the box, by the PATH this line sits at.
             *
             * <p>The grid writes by column and the graph by path, and they reach the same field: a row
             * and {@code country.name} name one thing however you arrive at it. That is why a change
             * made here shows up there without either view being rebuilt.
             */
            @Override
            public void commitEdit(dev.webfx.stack.db.query.cli.DqlEntityTree.Node unchanged) {
                javafx.scene.control.TextField box = typing;
                dev.webfx.stack.db.query.cli.DqlEntityTree.Node twig = getItem();
                Result result = view.shown;
                int row = rowOf(this);
                if (box != null && twig != null && result != null && result.editable())
                    applyEdit(view, result, row, twig.path(), box.getText());
                typing = null;
                super.commitEdit(unchanged);
                updateItem(getItem(), isEmpty());
            }

            /** The box while one is open — the committed value is read from it, not from the item. */
            private javafx.scene.control.TextField typing;
        });
        value.setEditable(true);
        value.setPrefWidth(420);
        // NEITHER COLUMN SORTS. The order of a row's lines is a statement -- what this entity HOLDS
        // first, what it POINTS AT after, alphabetical within each -- and sorting would replace it
        // with one that says nothing. It also keeps rowOf honest, since that reads a root's position
        // among its siblings and a sort reorders them in place.
        field.setSortable(false);
        value.setSortable(false);
        // THE LAST COLUMN TAKES WHAT IS LEFT. Without this the two columns keep their preferred widths
        // and the table draws a third, nameless, empty one over the remainder -- a column that holds
        // nothing and can never hold anything.
        view.explorer.setColumnResizePolicy(TreeTableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        view.explorer.getColumns().setAll(java.util.List.of(field, value));
        view.explorer.setPlaceholder(new Label("No entities behind this answer."));
    }

    /**
     * What a scalar inside a preview reads while a change waits on it, or null when none does.
     *
     * <p>Quoted as {@link dev.webfx.stack.db.query.cli.DqlEntityTree.Node#preview()} quotes it, and
     * for its reason: in a preview there is no room to say whether a value is empty, zero or absent,
     * so a text value wears quotes and the others do not. Whether it IS text is asked of the session,
     * which resolved the field to parse the value in the first place -- not inferred from what is
     * stored, which for a null says nothing about the column's type.
     */
    private static String pendingText(ResultView view, int row,
                                      dev.webfx.stack.db.query.cli.DqlEntityTree.Node scalar) {
        dev.webfx.stack.db.query.cli.DqlEntityEdit session = sessionOf(view.shown);
        if (session == null || row < 0 || scalar == null)
            return null;
        String changed = session.changedText(row, scalar.path());
        return changed == null ? null
             : session.textual(scalar.path()) ? "'" + changed + "'" : changed;
    }

    /**
     * One object's preview, drawn in the same colours its fields would be drawn in if opened.
     *
     * <p>Built from {@code previewed()} and nothing else, so what this shows and what
     * {@code value()} says are the same list cut at the same place -- the check holds the two to
     * agreeing, which is the only thing that stops a coloured rendering and a textual one drifting
     * apart until the one nobody looks at is wrong.
     */
    private HBox preview(ResultView view, int row, dev.webfx.stack.db.query.cli.DqlEntityTree.Node twig) {
        Theme.Syntax palette = Theme.syntax();
        // AN HBOX AND NOT A TEXTFLOW, which is what this was until a row came out five hundred pixels
        // tall. A TextFlow WRAPS: asked how tall it would like to be, it answers for the width it is
        // given, and inside a cell that question is asked at a width far narrower than the column
        // actually gets. So it reserved the height of a paragraph and then drew one line into the top
        // of it. A preview is one line by definition -- the column truncates it rather than wrapping
        // it -- and an HBox is the layout that means that.
        HBox flow = new HBox();
        flow.setAlignment(Pos.CENTER_LEFT);
        boolean first = true;
        for (dev.webfx.stack.db.query.cli.DqlEntityTree.Node scalar : twig.previewed()) {
            if (!first)
                flow.getChildren().add(piece(", ", Theme.INK.get(), false));
            first = false;
            flow.getChildren().add(piece(scalar.label(), palette.field(), true));
            flow.getChildren().add(piece(": ", Theme.INK.get(), false));
            // A CHANGE WAITING ON ONE OF THESE FIELDS IS SHOWN HERE TOO. A preview is the folded-up
            // form of the lines underneath it, and those read changedText already (see treeReads):
            // showing the stored value here meant the same field read two ways in one window
            // depending on whether its row happened to be open. It is the more misleading of the
            // two positions, since a folded row is the one a reader is NOT looking closely at.
            String waiting = pendingText(view, row, scalar);
            // The same rule one line deeper: inside a preview a value is still a value, and the
            // grid's own group cell (groupBox) has always drawn it plain and bold. Only the
            // punctuation between them stays quiet.
            flow.getChildren().add(piece(waiting != null ? waiting : scalar.preview(),
                // Dimmed for an EMPTY value -- but a field that was empty and now holds something
                // typed is no longer empty, and dimming it would say the change had not taken.
                waiting == null && scalar.empty() ? Theme.EXPIRED.get() : Theme.plain(), true));
        }
        if (twig.previewTruncated())
            flow.getChildren().add(piece(first ? "…" : ", …", Theme.EXPIRED.get(), false));
        return flow;
    }

    /**
     * A field beside the thing it leads to: {@code country · Country 77}.
     *
     * <p>Composed rather than written as one string because the two halves are two kinds of name, and
     * this window colours them differently everywhere else. The dot is dimmed: it is punctuation
     * joining them, not a third thing being said.
     */
    private HBox named(dev.webfx.stack.db.query.cli.DqlEntityTree.Node twig) {
        Theme.Syntax palette = Theme.syntax();
        HBox named = new HBox();
        named.setAlignment(Pos.CENTER_LEFT);
        named.getChildren().addAll(piece(twig.label(), palette.field(), true, !twig.asked()),
                                   piece(" · ", Theme.EXPIRED.get(), false, false),
                                   piece(twig.target(), palette.entity(), true, false));
        return named;
    }

    /**
     * The column headers of a drawn reading, painted as the fields they are.
     *
     * <p>In that reading a header IS a field path — it is what the statement asked for — so it is
     * painted by the same lexer and the same palette as the statement sitting directly above the
     * table. The two agreeing is the point: a word is one colour in this window, wherever it appears.
     *
     * <p>ONLY THAT READING. {@link Result#fieldHeaders()} says which, and says why: the raw reading's
     * headers are the server's column names, where {@code id} is a column that happens to be spelled
     * like a field, and a plan's or a receipt's are labels this tool wrote. Run through the lexer they
     * would come out coloured, and the colour would be a claim about their origin that is not true.
     * Those keep their plain text.
     *
     * <p>Called from {@code show} and again on a theme flip, for the reason the flip handler gives
     * about cells: a header is painted from Theme once, so unlike a cell it is not re-asked by
     * {@code refresh()} and would otherwise keep the other theme's palette over the new background.
     */
    private void paintHeaders(ResultView view) {
        Result result = view.shown;
        if (result == null)
            return;
        // THE SAME ROOT THE PAD ABOVE USES, found from the same statement. Without one a header is
        // lexed against the flat set of every field name in the model, which colours `country.name`
        // whether or not Country has a `name` -- the old over-colouring, kept as the fallback for a
        // statement whose scope cannot be told (an alias, two froms). Asking for the root is what
        // makes the header's colour mean the same thing as the statement's.
        String root = result.fieldHeaders() && view.statementIsExecutable
                      ? dev.webfx.stack.db.query.cli.DqlColouring.rootClassOf(view.statement,
                                                                             headerWords())
                      : null;
        List<? extends TableColumn<String[], ?>> columns = view.table.getColumns();
        for (int c = 0; c < columns.size() && c < result.headers.length; c++) {
            TableColumn<String[], ?> column = columns.get(c);
            if (!result.fieldHeaders()) {
                column.setGraphic(null);
                column.setText(result.headers[c]);
                continue;
            }
            // Text AND graphic would draw both. The header string stays reachable on the result, which
            // is where a repaint reads it from.
            column.setText(null);
            column.setGraphic(headerText(result.headers[c], root));
        }
    }

    /**
     * One header, lexed and coloured.
     *
     * <p>NO RED HERE, unlike the statement pad, which paints a refused class or field in the padlock's
     * ink. A column that came back was read. Marking it refused would have the answer on screen
     * contradicting itself, and the pad above already says whatever there is to say about the
     * statement.
     *
     * <p>An HBox for the reason {@link #preview} gives at length: a TextFlow wraps, and asked how tall
     * it wants to be inside a header it answers for a paragraph.
     *
     * <p>Returned inside a {@link CutToFit}, which is what keeps the words below in the column they
     * belong to. Nothing else does: a header's graphic is not clipped by anything above it.
     */
    private javafx.scene.Node headerText(String header, String root) {
        HBox flow = new HBox();
        // CENTRE, because that is where a header already sits. The label stretches this box to the
        // column's width, so CENTER_LEFT -- right for a cell, and what this was -- shunted every
        // painted header to the left edge while the plain ones beside it in the raw reading stayed
        // centred. The two readings would then differ in a way that has nothing to do with colour.
        flow.setAlignment(Pos.CENTER);
        Theme.Syntax palette = Theme.syntax();
        int at = 0;
        for (dev.webfx.stack.db.query.cli.DqlColouring.Span span : headerSpans(header, root)) {
            if (span.start() > at)
                flow.getChildren().add(gap(header.substring(at, span.start())));
            flow.getChildren().add(piece(header.substring(span.start(), span.end()),
                                         colourOf(span.kind(), palette), true));
            at = span.end();
        }
        if (at < header.length())
            flow.getChildren().add(gap(header.substring(at)));
        // THE WORDS ARE NOT THE WHOLE HEADER. What the column carries is the box below, whose one job
        // is to keep these words inside the width the column actually turned out to have.
        return new CutToFit(flow, Pos.CENTER);
    }

    /**
     * A painted header, kept inside its own column.
     *
     * <h3>What it is for</h3>
     *
     * <p>NOTHING CLIPS A COLUMN HEADER'S GRAPHIC. A table CELL is clipped by JavaFX itself — every one
     * carries a rectangle the width of its column (measured, not assumed) — and one made of plain TEXT truncates
     * itself with an ellipsis. A header made of NODES has neither: it stays exactly as wide as the words
     * in it, wherever the column's edges have got to. The constrained resize policy makes columns
     * narrower than they asked for as soon as more are asked for than fit, so a read of a class with many
     * fields drew its headers through one another the whole way across — {@code abcNames},
     * {@code accountPerson} and {@code accountPersonRevokedDate} in one smear. Reported by Bruno,
     * 2026-12-17, off a read of Person.
     *
     * <h3>Three things, and the first alone is not enough</h3>
     *
     * <p>An HBox refuses to be narrower than the words in it, so it is told it may be
     * ({@code setMinWidth(0)}). Measured: with that line the box is the header's width exactly, and
     * without it the box is the words' width whatever the header's is. But that fixes the BOX and not
     * the drawing — a box does not clip what it holds, and the words carried on being painted past both
     * its edges. So the words are clipped to it.
     *
     * <p>And a clip that says nothing about itself is a worse lie than the overlap was.
     * {@code accountPerson} is a real field of Person and so is {@code accountPersonRevokedDate}; a
     * silent cut turns the second into the first, and nothing on screen says the name goes on. So a cut
     * header ends in a mark — the one a PLAIN header would have ended in, read off a Label rather than
     * spelled here, because the two readings of one answer are one toggle apart and should cut a name
     * the same way.
     */
    /**
     * Words held inside the room they were given, with a mark where they had to stop.
     *
     * <p>TWO THINGS NEED THIS AND THEY FAIL IN OPPOSITE DIRECTIONS, which is why one box does both
     * rather than each being fixed where it sits. A painted COLUMN HEADER is laid out at the width of
     * its own words, so it spills out of both ends of its column and into its neighbours. A GROUP CELL
     * does not spill: JavaFX hangs a clip the width of the column on every cell, so the cell is cut
     * neatly at its edge, mid-glyph, with nothing at all to say it happened. The second is the worse
     * of the two — a header smeared over its neighbour is obviously broken, while
     * {@code United Kingdom · Euro} reads as a value that simply ends there.
     *
     * <p>It does not CHOOSE the width it holds to: whatever lays it out gives it one — its column for
     * a header, the cell's own skin for a cell — and it holds the words to that. A binding onto the
     * cell's width was written first and taken out the same day, once a mutation run showed every
     * assertion still passing without it: a graphic that says it may be shrunk is already handed the
     * cell's content width, so the binding was doing nothing but adding a listener per cell.
     */
    private static final class CutToFit extends StackPane {

        private final HBox words;
        private final javafx.scene.text.Text more;
        private final javafx.scene.shape.Rectangle room = new javafx.scene.shape.Rectangle();
        /** Where the words sit while they all fit. Cut, they always start at the left. */
        private final Pos whenItFits;

        CutToFit(HBox words, Pos whenItFits) {
            this.words = words;
            this.whenItFits = whenItFits;
            // DIMMED, as everything that says "there is more of this than you can see" is dimmed in
            // this window: the preview's trailing `…`, the dot joining two names.
            this.more = piece(cutMark(), Theme.EXPIRED.get(), false);
            // AN HBOX WILL NOT GO BELOW THE WIDTH OF ITS WORDS unless it is told it may, and this is
            // the line that tells it. Both need it: without it the words keep their natural width
            // inside a box that has already been narrowed and spill straight back out of it --
            // measured by mutation on 2027-01-02, a cell's words 383 wide in 132 of room, and eight
            // of twelve headers drawn wider than the column they belong to.
            words.setMinWidth(0);
            words.setClip(room);
            // THIS ONE IS THE HEADER'S, and the same mutation run is how that was learned rather than
            // assumed: taking it away fails HeaderCutCheck and leaves CellCutCheck entirely green. A
            // column lays its graphic out at the width the graphic asks for, so a header that cannot
            // shrink stays its natural width and spills out of both ends; a cell's skin shrinks a
            // graphic that may be shrunk and was handing this box the room it had all along. Set for
            // both regardless, so what the box does does not depend on which of the two laid it out.
            setMinWidth(0);
            getChildren().addAll(words, more);
            // PLACED BY HAND IN layoutChildren, not pinned to the far edge: the clip now stops at a
            // whole letter, which is usually short of the edge, and a mark left at the edge would float
            // a letter's width away from the word it stands in for.
            StackPane.setAlignment(more, Pos.CENTER_LEFT);
        }

        @Override
        protected void layoutChildren() {
            double have = getWidth();
            boolean cut = words.prefWidth(-1) > have + 0.5;
            // WHERE IT BELONGS WHILE IT FITS -- centred under a header, left in a cell -- and hard left
            // once it does not: centring something too long for its room cuts the START of it as well as
            // the end, and the start is the half that says what this is.
            words.setAlignment(cut ? Pos.CENTER_LEFT : whenItFits);
            more.setVisible(cut);
            super.layoutChildren();
            // A CLIP IS A RECTANGLE, AND A RECTANGLE KNOWS NOTHING ABOUT LETTERS. Left at the edge it
            // slices whichever glyph straddles that edge down the middle -- and half a letter is not a
            // letter that is missing, it is a DIFFERENT letter. Found by opening the window and
            // looking, 2027-01-02: `bookedCount` cut to `bookec`, `organization.name` to
            // `organizatic`, and a country whose `B` was left reading as an `E`. The plain cell beside
            // it, truncated by JavaFX itself, never does this -- it stops at a whole character -- so
            // the clip is pulled back to one too. The mark still begins where the clip stops.
            double stop = Math.max(0, cut ? wholeLettersBefore(words, have - more.prefWidth(-1)) : have);
            room.setWidth(stop);
            room.setHeight(getHeight());
            more.setTranslateX(cut ? stop : 0);
        }
    }


    /**
     * Where a clip must stop so that it cuts BETWEEN letters and not through one.
     *
     * <p>Walks the pieces to the one the edge falls inside and asks how much of it fits whole. A piece
     * that ends before the edge is kept entire; a piece that starts after it is dropped entire; only
     * the one that straddles is measured, and only that one costs anything — a binary search over its
     * characters, about six measurements for a name of any length anyone writes.
     *
     * <p>Not a piece of text: a piece that is not letters (none is drawn here today) is kept whole or
     * dropped whole, because there is no sensible half of it.
     */
    private static double wholeLettersBefore(HBox words, double edge) {
        if (edge <= 0)
            return 0;
        double ends = 0;
        for (Node child : words.getChildrenUnmodifiable()) {
            javafx.geometry.Bounds where = child.getBoundsInParent();
            // A THIRD OF A PIXEL IS NOT A LETTER. A piece's drawn bounds and the width its own letters
            // measure to differ by a fraction, so an exact comparison here drops the last character of
            // a piece that ends within a rounding error of the edge -- which showed up as two widths
            // in thirty where more would have fitted than was kept.
            if (where.getMaxX() <= edge + 0.5) {
                ends = where.getMaxX();
                continue;
            }
            if (where.getMinX() >= edge)
                return ends;
            if (child instanceof javafx.scene.text.Text written)
                return where.getMinX() + widestPrefix(written, edge - where.getMinX());
            return Math.max(ends, where.getMinX());
        }
        return edge;
    }

    /** How much of this piece's text fits in that much room, measured to the end of a whole character. */
    private static double widestPrefix(javafx.scene.text.Text written, double room) {
        String said = written.getText();
        if (said == null || said.isEmpty())
            return 0;
        javafx.scene.text.Text ruler = ruler();
        // THE PIECE'S OWN FONT, not the default one: these pieces are bold where the grid is bold and
        // the lexer's palette sets no size, so a ruler in the default font would measure a different
        // string every time and cut in the wrong place.
        ruler.setFont(written.getFont());
        int fits = 0;
        for (int low = 0, high = said.length(); low <= high; ) {
            int middle = (low + high) / 2;
            ruler.setText(said.substring(0, middle));
            if (ruler.getLayoutBounds().getWidth() <= room + 0.5) {
                fits = middle;
                low = middle + 1;
            } else
                high = middle - 1;
        }
        // A CHARACTER AND A CODE UNIT ARE NOT THE SAME THING. Nothing in this window writes outside the
        // basic plane today, but a name that did would be cut between the two halves of one character,
        // which draws as the replacement glyph -- a worse lie than the half letter this fixes.
        if (fits > 0 && Character.isHighSurrogate(said.charAt(fits - 1)))
            fits--;
        ruler.setText(said.substring(0, fits));
        return ruler.getLayoutBounds().getWidth();
    }

    private static javafx.scene.text.Text ruler;

    /**
     * A text node that is never shown, kept only to measure with.
     *
     * <p>Lazily, for the reason {@link #cutMark()} is: this class is loaded long before the toolkit is
     * up, and a node built at class-loading time would be built against no toolkit at all.
     */
    private static javafx.scene.text.Text ruler() {
        if (ruler == null)
            ruler = new javafx.scene.text.Text();
        return ruler;
    }

    /**
     * The mark a cut header ends in.
     *
     * <p>READ OFF A LABEL rather than written here, so a painted header cuts a name exactly as the raw
     * reading's plain header beside it does. The two are one toggle apart; a window that truncated them
     * differently would be saying something about the difference between the readings, and there is
     * nothing to say.
     *
     * <p>Lazily, for the reason {@link #headerWords()} is lazy: a Control cannot be built before the
     * toolkit is up, and this class is loaded well before it is.
     */
    private static String cutMark;

    private static String cutMark() {
        if (cutMark == null)
            cutMark = new Label().getEllipsisString();
        return cutMark;
    }

    /**
     * What sits BETWEEN two names in a header, dimmed where it is punctuation and not where it is not.
     *
     * <p>The dot in {@code country.name} is punctuation joining two names, exactly as the one in
     * {@link #named} is, and it is dimmed for the same reason. But EXPIRED means something in this
     * window — a value that is absent — so a word the lexer did not recognise, an alias say, must not
     * be dimmed just because it fell between spans. It stays in ordinary ink: unremarkable, which is
     * the truth about it.
     */
    private static javafx.scene.text.Text gap(String between) {
        // The middle dot is in the set for the same reason the full stop is: it joins two names, in a
        // group cell as the dot joins them in a header. One rule about punctuation between names.
        boolean punctuation = !between.isEmpty()
                              && between.chars().allMatch(ch -> ".,()[] ·".indexOf(ch) >= 0);
        return piece(between, punctuation ? Theme.EXPIRED.get() : Theme.INK.get(), false);
    }

    /** The decorator's colour rule, minus the refusals — see {@link #headerText}. */
    private static javafx.scene.paint.Color colourOf(dev.webfx.stack.db.query.cli.DqlColouring.Kind kind,
                                                     Theme.Syntax palette) {
        return switch (kind) {
            case KEYWORD -> palette.keyword();
            case CLASS -> palette.entity();
            case FIELD -> palette.field();
            case PARAMETER -> palette.parameter();
            case COMMENT -> palette.comment();
        };
    }

    /**
     * The vocabulary headers are lexed against, settled once it has one.
     *
     * <p>Cached the way {@code DqlSyntaxDecorator} caches its own, and for the same reason: the domain
     * model is not loaded when the window opens, and a vocabulary read before it is loaded is empty.
     * Caching THAT would leave every header in this window colourless for the rest of the session,
     * with nothing on screen to say why.
     */
    private dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary headerWords =
        dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary.EMPTY;

    private dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary headerWords() {
        if (headerWords.classNames().isEmpty()) {
            var read = dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary
                .of(org.kadampabookings.kbs.cli.config.KbsDataSource.ID);
            if (!read.classNames().isEmpty())
                headerWords = read;
        }
        return headerWords;
    }

    private java.util.List<dev.webfx.stack.db.query.cli.DqlColouring.Span> headerSpans(String header,
                                                                                      String root) {
        try {
            // A HEADER HAS NO `from` OF ITS OWN, so the root cannot be found from the header -- it is
            // the statement's, handed down by paintHeaders. Null is the flat colouring, not none.
            return dev.webfx.stack.db.query.cli.DqlColouring
                .spans(header, headerWords(), false, root);
        } catch (Exception cannotLex) {
            // A header this tool cannot lex is drawn plain, which is what it would have been anyway.
            return java.util.List.of();
        }
    }

    /** One coloured run of a composed cell. */
    private static javafx.scene.text.Text piece(String said, javafx.scene.paint.Color colour,
                                                boolean bold) {
        return piece(said, colour, bold, false);
    }

    private static javafx.scene.text.Text piece(String said, javafx.scene.paint.Color colour,
                                                boolean bold, boolean italic) {
        javafx.scene.text.Text piece = new javafx.scene.text.Text(said);
        piece.setFill(colour);
        if (bold || italic)
            piece.setStyle((bold ? "-fx-font-weight: bold;" : "")
                           + (italic ? " -fx-font-style: italic;" : ""));
        return piece;
    }

    /**
     * Puts this tab's entities on screen as a graph, one line per row of the answer.
     *
     * <p>Numbered like an array, because that is what it is: the rows in the order the server sent them,
     * each opening onto the object the table drew its cells from. The row's own line shows the entity's
     * class and key -- a row IS its identity, and its fields are what hangs off that.
     */
    private void showExplorer(ResultView view) {
        if (view.explorer.getColumns().isEmpty())
            dressExplorer(view);
        TreeItem<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> root = new TreeItem<>(null);
        if (view.entities != null)
            for (dev.webfx.stack.db.query.cli.DqlEntityTree.Node node : view.entities)
                root.getChildren().add(new LazyTwig(node));
        view.explorer.setRoot(root);
        view.explorer.setShowRoot(false);
        // As the grid: JavaFX asks the VIEW before the column, so a column nobody can type in is what
        // an editable column in a view that is not amounts to.
        view.explorer.setEditable(view.shown != null && view.shown.editable());
        view.showTree();
        // BOTH BUTTONS, HERE, because putting the graph on screen is what changes what either of them
        // means -- and a path that showed the tree without saying so left Tree unpressed and Raw still
        // offering to re-read a grid that was no longer in front of anybody.
        syncShapes(view);
    }

    /**
     * Draws this answer in the shape the operator asked for.
     *
     * <p>THREE SEGMENTS, TWO REMEMBERED PREFERENCES, and that is not an oversight. "Which reading" and
     * "graph or grid" really are two questions: the entities are the same objects whichever reading
     * their rows came from — {@code bothReadings} puts the same graph on both on purpose — so the tree
     * sits over either, and leaving it carries you back to the reading you were in rather than to a
     * default. Collapsing them into one stored mode would make Tree forget which table it came from.
     *
     * <p>The preference is written down BEFORE anything is drawn, because {@link #show} consults it to
     * decide whether an incoming answer opens as a tree. Choosing Table and having the answer redrawn
     * as a tree by the preference it just replaced is the kind of fight between two states that a
     * single ordering settles.
     *
     * <p>A request this answer cannot grant leaves the screen alone and the control is put back where
     * it was. That is not dead code for disabled segments: a disabled button can still be reached by
     * keyboard in some skins, and this is the one place that decides what is possible.
     */
    private void chooseShape(ResultShape wanted) {
        ResultView view = currentView();
        if (view == null || view.planShown) {
            syncShapes(view);
            return;
        }
        preferExplorer = wanted == ResultShape.TREE;
        layout.saveExplorerTree(preferExplorer);
        if (wanted == ResultShape.TREE) {
            if (view.entities != null && !view.entities.isEmpty())
                showExplorer(view);
            syncShapes(view);
            return;
        }
        // TABLE SAYS "the grid", not "which grid". Whichever reading this tab holds is the one drawn,
        // and the menu on the table is where that second question is asked -- see rawReadingItem.
        if (view.treeShown)
            view.showRows();
        syncShapes(view);
    }

    /**
     * Points the control at the tab in front: lights the shape on screen, and offers only the shapes
     * this answer can actually be drawn in.
     *
     * <p>A plan is none of the three. It takes the table's place rather than sitting beside it, so
     * every segment stands down, lit by none — an offer to redraw rows that are not on screen is an
     * offer that cannot be kept. An EMPTY tab is the opposite case and is handled first: there is no
     * answer to describe, so the control shows the choice it is holding for the next one.
     *
     * <p>An aggregate is the interesting case: no entities to walk and only the raw reading to show,
     * so Raw is lit with the other two dead. Lit AND unavailable is the honest pair there — it says
     * "this is what you are looking at, and there is nothing else to look at" where a dark control
     * would have said neither.
     */
    private void syncShapes(ResultView view) {
        boolean plan = view == null || view.planShown;
        // NOTHING RUN YET is its own state, and it used to fall through to the one below and light
        // Table: an operator who left the window in Tree found it saying Table on the way back in, and
        // then watched it jump to Tree the moment they ran anything. The preference had been kept
        // correctly all along -- the control was describing an answer that did not exist. With no
        // answer on screen the segments are not reading anything, they are choosing where the next
        // answer will open, so what they show is the preference itself and all three stay live.
        if (!plan && view.shown == null) {
            treeShape.setDisable(false);
            tableShape.setDisable(false);
            treeShape.setSelected(preferExplorer);
            tableShape.setSelected(!preferExplorer);
            rawReadingItem.setDisable(false);
            rawReadingItem.setSelected(preferRawReading);
            return;
        }
        boolean walkable = !plan && view.entities != null && !view.entities.isEmpty();
        boolean raw = !plan && view.shown != null && view.shown.rawReading();
        boolean hasOther = !plan && view.alternate != null;
        treeShape.setDisable(!walkable);
        // A GRID IS ALWAYS AVAILABLE where there is an answer at all, whichever reading it is in --
        // that is the point of asking shape and reading separately. Only a plan takes the grid away.
        tableShape.setDisable(plan);
        boolean tree = !plan && view.treeShown;
        treeShape.setSelected(tree);
        tableShape.setSelected(!plan && !tree);
        // The tick describes the answer; dead where there is no other reading to go to. An aggregate
        // is the lit-and-barred case: ticked, because that IS what is on screen, and unavailable,
        // because there is nothing else to show.
        rawReadingItem.setDisable(plan || !hasOther);
        rawReadingItem.setSelected(raw);
    }

    /**
     * How wide a result column asks to be: enough for its widest value, within reason.
     *
     * <h3>Why ask at all, when the policy will resize them anyway</h3>
     *
     * <p>A constrained policy divides the width in proportion to what the columns ASK for, so columns that
     * all ask for the same thing all get the same thing — and a table of centre names beside a table of
     * country names is then half wasted and half truncated. The widths here are the ratio the policy works
     * from; the policy still makes them fill the window exactly.
     *
     * <h3>The cap is the point of the method</h3>
     *
     * <p>Without one, a single long value — a note, an address, a description — asks for the whole window
     * and squeezes every other column to nothing, which is the same failure in the other direction. A
     * column may ask for 340px however long its longest value is, so a wide column stays wide and a very
     * wide one stops growing. 7px per character is near enough for the default font; this decides a ratio,
     * not a layout, and the policy measures what actually fits.
     */
    private static double preferredWidth(String header, List<String[]> rows, int index) {
        int longest = header == null ? 0 : header.length();
        for (String[] row : rows)
            if (index < row.length && row[index] != null)
                longest = Math.max(longest, row[index].length());
        return Math.min(340, Math.max(80, longest * 7 + 24));
    }
}
