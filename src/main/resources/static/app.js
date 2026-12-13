"use strict";

/**
 * SQL Query Coach - Frontend Logic
 * Security note: All server, database, and LLM output is rendered strictly with
 * textContent and DOM node creation (never innerHTML) to prevent XSS attacks.
 */

const askForm = document.getElementById("ask-form");
const questionInput = document.getElementById("question-input");
const questionCounter = document.getElementById("question-counter");
const askBtn = document.getElementById("ask-btn");

const sqlInput = document.getElementById("sql-input");
const runBtn = document.getElementById("run-btn");
const checkBtn = document.getElementById("check-btn");

const schemaToggleBtn = document.getElementById("schema-toggle-btn");
const schemaPanel = document.getElementById("schema-panel");
const schemaContent = document.getElementById("schema-content");

const loadingBanner = document.getElementById("loading-banner");
const loadingText = document.getElementById("loading-text");
const errorBanner = document.getElementById("error-banner");
const errorMessage = document.getElementById("error-message");

const coachGrid = document.getElementById("coach-grid");
const generatedSqlPanel = document.getElementById("generated-sql-panel");
const generatedSqlCode = document.getElementById("generated-sql-code");
const copySqlBtn = document.getElementById("copy-sql-btn");

const explanationPanel = document.getElementById("explanation-panel");
const explanationHeading = document.getElementById("explanation-heading");
const coachBadge = document.getElementById("coach-badge");
const explanationText = document.getElementById("explanation-text");
const suggestedSqlBox = document.getElementById("suggested-sql-box");
const suggestedSqlCode = document.getElementById("suggested-sql-code");
const useSuggestedBtn = document.getElementById("use-suggested-btn");

const resultsPanel = document.getElementById("results-panel");
const resultsCount = document.getElementById("results-count");
const truncationNotice = document.getElementById("truncation-notice");
const resultsTableWrap = document.getElementById("results-table-wrap");

const exampleChips = document.getElementById("example-chips");

let schemaLoaded = false;

// --- Event Listeners ---

questionInput.addEventListener("input", updateQuestionCounter);

askForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    await handleAsk();
});

runBtn.addEventListener("click", async () => {
    await handleRunSql();
});

checkBtn.addEventListener("click", async () => {
    await handleCheckSql();
});

schemaToggleBtn.addEventListener("click", async () => {
    const isHidden = schemaPanel.hidden;
    schemaPanel.hidden = !isHidden;
    schemaToggleBtn.setAttribute("aria-expanded", String(isHidden));
    schemaToggleBtn.textContent = isHidden ? "Hide Database Schema" : "Show Database Schema";

    if (isHidden && !schemaLoaded) {
        await loadSchema();
    }
});

exampleChips.addEventListener("click", async (event) => {
    const chip = event.target.closest(".chip");
    if (!chip) {
        return;
    }
    const question = chip.dataset.question || "";
    questionInput.value = question;
    updateQuestionCounter();
    await handleAsk();
});

copySqlBtn.addEventListener("click", () => {
    sqlInput.value = generatedSqlCode.textContent || "";
    sqlInput.focus();
});

useSuggestedBtn.addEventListener("click", () => {
    sqlInput.value = suggestedSqlCode.textContent || "";
    sqlInput.focus();
});

// Initialize counter on page load
updateQuestionCounter();

// --- Core API Workflows ---

async function handleAsk() {
    const question = questionInput.value.trim();
    if (!question) {
        showError("Please enter a question in plain English first.");
        return;
    }
    if (question.length > 500) {
        showError("Question must be 500 characters or fewer.");
        return;
    }

    clearError();
    setLoading(true, "Generating SQL and running safely...");

    try {
        const data = await postJson("/api/query/ask", { question });

        // Show generated SQL and step-by-step explanation
        generatedSqlCode.textContent = data.sql || "";
        generatedSqlPanel.hidden = false;

        explanationHeading.textContent = "Step-by-Step Explanation";
        coachBadge.hidden = true;
        suggestedSqlBox.hidden = true;
        explanationText.textContent = data.explanation || "";
        explanationPanel.hidden = false;
        coachGrid.hidden = false;

        renderResults(data);
    } catch (err) {
        showError(err.message);
    } finally {
        setLoading(false);
    }
}

async function handleRunSql() {
    const sql = sqlInput.value.trim();
    if (!sql) {
        showError("Please enter a SELECT query to run.");
        return;
    }

    clearError();
    setLoading(true, "Running SQL against read-only database...");

    try {
        const data = await postJson("/api/query/run", { sql });

        // Hide AI panels so it is clear the results came directly from the student's SQL
        coachGrid.hidden = true;
        generatedSqlPanel.hidden = true;
        explanationPanel.hidden = true;

        renderResults(data);
    } catch (err) {
        showError(err.message);
    } finally {
        setLoading(false);
    }
}

async function handleCheckSql() {
    const sql = sqlInput.value.trim();
    const question = questionInput.value.trim();
    if (!sql) {
        showError("Please enter a SQL query to check.");
        return;
    }
    if (question.length > 500) {
        showError("Question must be 500 characters or fewer.");
        return;
    }

    clearError();
    setLoading(true, "Reviewing your SQL query...");

    try {
        const data = await postJson("/api/query/check", {
            question: question || null,
            sql
        });

        generatedSqlPanel.hidden = true;
        explanationHeading.textContent = "Query Coach Feedback";
        coachBadge.hidden = false;
        coachBadge.textContent = data.valid ? "Looks good" : "Needs adjustment";
        coachBadge.className = data.valid ? "badge badge-success" : "badge badge-warning";

        explanationText.textContent = data.feedback || "";

        if (data.suggestedSql && data.suggestedSql.trim().length > 0) {
            suggestedSqlCode.textContent = data.suggestedSql;
            suggestedSqlBox.hidden = false;
        } else {
            suggestedSqlCode.textContent = "";
            suggestedSqlBox.hidden = true;
        }

        explanationPanel.hidden = false;
        coachGrid.hidden = false;
    } catch (err) {
        showError(err.message);
    } finally {
        setLoading(false);
    }
}

async function loadSchema() {
    const loadingMsg = document.createElement("p");
    loadingMsg.className = "muted";
    loadingMsg.textContent = "Loading schema metadata...";
    schemaContent.replaceChildren(loadingMsg);

    try {
        const response = await fetch("/api/schema");
        const data = await parseResponseJson(response);
        if (!response.ok) {
            throw new Error(data.message || "Could not load database schema.");
        }
        renderSchema(data);
        schemaLoaded = true;
    } catch (err) {
        const errMsg = document.createElement("p");
        errMsg.className = "muted";
        errMsg.textContent = err.message || "Failed to load schema.";
        schemaContent.replaceChildren(errMsg);
    }
}

// --- Safe DOM Rendering Helpers (No innerHTML) ---

function renderSchema(schema) {
    const fragment = document.createDocumentFragment();

    for (const table of schema.tables || []) {
        const card = document.createElement("div");
        card.className = "schema-table-card";

        const title = document.createElement("h3");
        title.className = "schema-table-title";
        title.textContent = table.name;
        card.appendChild(title);

        const list = document.createElement("ul");
        list.className = "schema-col-list";

        for (const col of table.columns || []) {
            const item = document.createElement("li");

            const nameSpan = document.createElement("span");
            nameSpan.className = "schema-col-name";
            nameSpan.textContent = col.name;

            const typeSpan = document.createElement("span");
            typeSpan.className = "schema-col-type";
            typeSpan.textContent = col.type + (col.nullable ? " (NULL)" : " (NOT NULL)");

            item.appendChild(nameSpan);
            item.appendChild(typeSpan);
            list.appendChild(item);
        }

        card.appendChild(list);
        fragment.appendChild(card);
    }

    if (schema.foreignKeys && schema.foreignKeys.length > 0) {
        const fkBox = document.createElement("div");
        fkBox.className = "schema-fk-box";

        const fkLabel = document.createElement("strong");
        fkLabel.textContent = "Foreign keys: ";
        fkBox.appendChild(fkLabel);

        const fkList = schema.foreignKeys
            .map((fk) => `${fk.sourceTable}.${fk.sourceColumn} -> ${fk.targetTable}.${fk.targetColumn}`)
            .join("  |  ");
        fkBox.appendChild(document.createTextNode(fkList));
        fragment.appendChild(fkBox);
    }

    schemaContent.replaceChildren(fragment);
}

function renderResults(data) {
    const columns = data.columns || [];
    const rows = data.rows || [];
    const rowCount = typeof data.rowCount === "number" ? data.rowCount : rows.length;

    resultsCount.textContent = `${rowCount} ${rowCount === 1 ? "row" : "rows"}`;
    truncationNotice.hidden = !Boolean(data.truncated);

    if (columns.length === 0) {
        const empty = document.createElement("p");
        empty.className = "empty-state";
        empty.textContent = "Query executed successfully, but returned no columns.";
        resultsTableWrap.replaceChildren(empty);
        resultsPanel.hidden = false;
        return;
    }

    const table = document.createElement("table");
    const thead = document.createElement("thead");
    const headerRow = document.createElement("tr");

    for (const colName of columns) {
        const th = document.createElement("th");
        th.scope = "col";
        th.textContent = String(colName);
        headerRow.appendChild(th);
    }
    thead.appendChild(headerRow);
    table.appendChild(thead);

    const tbody = document.createElement("tbody");

    if (rows.length === 0) {
        const emptyRow = document.createElement("tr");
        const td = document.createElement("td");
        td.colSpan = columns.length;
        td.className = "null-cell";
        td.textContent = "No matching rows returned.";
        emptyRow.appendChild(td);
        tbody.appendChild(emptyRow);
    } else {
        for (const row of rows) {
            const tr = document.createElement("tr");
            for (const cellValue of row) {
                const td = document.createElement("td");
                if (cellValue === null || cellValue === undefined) {
                    td.className = "null-cell";
                    td.textContent = "NULL";
                } else {
                    td.textContent = String(cellValue);
                }
                tr.appendChild(td);
            }
            tbody.appendChild(tr);
        }
    }

    table.appendChild(tbody);
    resultsTableWrap.replaceChildren(table);
    resultsPanel.hidden = false;
}

// --- Network & UI State Helpers ---

async function postJson(url, payload) {
    const response = await fetch(url, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(payload)
    });

    const data = await parseResponseJson(response);
    if (!response.ok) {
        const message = data && data.message
            ? data.message
            : `Request failed (HTTP ${response.status}).`;
        throw new Error(message);
    }
    return data;
}

async function parseResponseJson(response) {
    const text = await response.text();
    if (!text) {
        return {};
    }
    try {
        return JSON.parse(text);
    } catch {
        return { message: `Unexpected server response (HTTP ${response.status}).` };
    }
}

function updateQuestionCounter() {
    const len = questionInput.value.length;
    questionCounter.textContent = `${len} / 500`;
}

function setLoading(isLoading, message) {
    askBtn.disabled = isLoading;
    runBtn.disabled = isLoading;
    checkBtn.disabled = isLoading;
    loadingText.textContent = message || "Working...";
    loadingBanner.hidden = !isLoading;
}

function showError(message) {
    errorMessage.textContent = message || "Something went wrong.";
    errorBanner.hidden = false;
}

function clearError() {
    errorMessage.textContent = "";
    errorBanner.hidden = true;
}
