import { useEffect, useRef, useState } from 'react';
import pythonCore from 'skulpt/dist/skulpt.min.js?url';
import pythonLibrary from 'skulpt/dist/skulpt-stdlib.js?url';
import runnerHtml from '../api/code-runner.html?raw';
import { apiFetch } from '../api/client';
import { codingLanguages, RUNNER_CHECK_OUTPUT } from '../api/codingLanguages';

let pythonRuntime;

function loadPython() {
  pythonRuntime ??= Promise.all([pythonCore, pythonLibrary].map(async url => {
    const response = await fetch(url);
    if (!response.ok) throw new Error('The Python runtime could not be loaded.');
    return response.text();
  })).then(parts => parts.join('\n')).catch(error => {
    pythonRuntime = undefined;
    throw error;
  });
  return pythonRuntime;
}

function comparableOutput(value) {
  const trimmed = value?.trim() ?? '';
  return trimmed;
}

function sampleMatches(actual, expected) {
  if (comparableOutput(actual) === comparableOutput(expected)) return true;
  // The published structured samples are arrays of small integers. Ignore spacing only for
  // that exact output shape, without coercing numeric types or losing integer precision.
  const integerArray = /^\[\s*(?:-?\d+(?:\s*,\s*-?\d+)*)?\s*\]$/;
  const left = comparableOutput(actual);
  const right = comparableOutput(expected);
  return integerArray.test(left) && integerArray.test(right) && left.replace(/\s/g, '') === right.replace(/\s/g, '');
}

export default function CodingWorkspace({ question, code, onChange, disabled, language, onLanguageChange }) {
  const frame = useRef(null);
  const active = useRef(null);
  const timer = useRef(null);
  const drafts = useRef({});
  const consent = useRef(new Set());
  const [ready, setReady] = useState(false);
  const [frameKey, setFrameKey] = useState(0);
  const [runnerError, setRunnerError] = useState('');
  const [running, setRunning] = useState(false);
  const [input, setInput] = useState(question.exampleInput ?? '');
  const [result, setResult] = useState(null);
  const [check, setCheck] = useState('');
  const selected = codingLanguages[language] ?? codingLanguages.javascript;
  const canRun = selected.hosted || ready;

  function showResult(value, execution) {
    if (execution.starter) {
      const message = value.error ?? (value.output?.trim() === (language === 'java' ? '42' : RUNNER_CHECK_OUTPUT)
        ? 'Runner check passed.'
        : 'Runner check did not produce the expected output.');
      setCheck(message);
      return;
    }
    setResult({ ...value, sample: execution.sample });
  }

  useEffect(() => {
    function receive(event) {
      if (event.source !== frame.current?.contentWindow || event.origin !== 'null') return;
      if (event.data?.type === 'runner-ready') {
        setReady(true);
        setRunnerError('');
        return;
      }
      if (!active.current || event.data?.type !== 'code-result' || event.data.id !== active.current.id) return;
      clearTimeout(timer.current);
      showResult(event.data, active.current);
      setRunning(false);
      active.current = null;
    }
    window.addEventListener('message', receive);
    return () => {
      clearTimeout(timer.current);
      active.current?.controller?.abort();
      active.current = null;
      window.removeEventListener('message', receive);
    };
  }, []);

  useEffect(() => {
    if (ready) return;
    const ping = () => frame.current?.contentWindow?.postMessage({type: 'runner-ping'}, '*');
    ping();
    const retry = setInterval(ping, 300);
    const limit = setTimeout(() => {
      clearInterval(retry);
      setRunnerError('The code runner could not initialize. Reload it and try again.');
    }, 5000);
    return () => { clearInterval(retry); clearTimeout(limit); };
  }, [ready, frameKey]);

  async function run(mode) {
    if (!canRun || active.current) return;
    if (selected.hosted && !consent.current.has(selected.provider)) {
      const message = mode === 'starter' ? `Run a built-in test program on ${selected.provider}?`
        : `Send this code and its input to ${selected.provider} for compilation and execution? Interview details and recordings stay in InterviewIQ.`;
      if (!window.confirm(message)) return;
      if (mode !== 'starter') consent.current.add(selected.provider);
    }
    const sample = mode === 'sample' || (mode === 'run' && question.exampleOutput != null && input === question.exampleInput);
    const starter = mode === 'starter';
    const source = starter ? selected.probe : code;
    const javaCheck = starter && language === 'java';
    const id = crypto.randomUUID();
    active.current = { id, sample, starter };
    if (starter) setCheck('Checking the runner…');
    else setResult(null);
    setRunning(true);
    try {
      const stdin = starter ? (javaCheck ? '21' : '') : sample ? question.exampleInput : input;
      if (selected.hosted) {
        const controller = new AbortController();
        active.current.controller = controller;
        const runResult = await apiFetch('/coding/run', { method: 'POST', signal: controller.signal,
          body: JSON.stringify({ language, code: source, input: stdin, consent: true }) });
        if (active.current?.id !== id) return;
        if (!runResult || typeof runResult.status !== 'string' || typeof runResult.output !== 'string') {
          throw new Error('The backend returned an invalid compiler result. Restart InterviewIQ and try again.');
        }
        const error = runResult.signal ? `Program stopped by ${runResult.signal}.`
          : runResult.status !== '0' ? (runResult.compilerMessages && !runResult.output && !runResult.programError
            ? `Execution did not complete (exit ${runResult.status}). See compiler diagnostics.`
            : `Program exited with status ${runResult.status}.`) : undefined;
        showResult({ ...runResult, error }, active.current);
        active.current = null;
        setRunning(false);
        return;
      }
      let program = source;
      let runtime;
      if (language === 'typescript') {
        const compiler = await import('typescript');
        const ts = compiler.default ?? compiler;
        const compiled = ts.transpileModule(source, {
          compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.None },
          reportDiagnostics: true, fileName: 'solution.ts',
        });
        const errors = compiled.diagnostics.filter(diagnostic => diagnostic.category === ts.DiagnosticCategory.Error);
        if (errors.length) throw new Error(errors.map(d => ts.flattenDiagnosticMessageText(d.messageText, '\n')).join('\n'));
        program = compiled.outputText;
      } else if (language === 'python') {
        runtime = await loadPython();
      }
      if (active.current?.id !== id) return;
      frame.current.contentWindow.postMessage({ type: 'run-code', id, code: program, language, runtime, compileOnly: mode === 'compile',
        input: stdin }, '*');
    } catch (error) {
      if (active.current?.id !== id) return;
      const execution = active.current;
      active.current = null;
      setRunning(false);
      showResult({ error: selected.hosted && error.status === 404
        ? 'The compiler endpoint is missing from the running backend. Restart InterviewIQ with the latest code.'
        : error.message }, execution);
      return;
    }
    timer.current = setTimeout(() => {
      const execution = active.current;
      if (!execution) return;
      active.current = null;
      setRunning(false);
      showResult({ error: 'The browser code runner did not respond.' }, execution);
    }, 5500);
  }

  function selectLanguage(next) {
    drafts.current[language] = code;
    onLanguageChange(next);
    onChange(drafts.current[next] ?? '');
    setResult(null);
    setCheck('');
  }

  return <section className="coding-workspace">
    <header className="coding-toolbar">
    <h3>Coding workspace</h3>
    <label>Language <select value={language} disabled={disabled || running} onChange={e => selectLanguage(e.target.value)}>
      {Object.entries(codingLanguages).map(([value, item]) => <option value={value} key={value}>{item.label}</option>)}
    </select></label>
    </header>
    {selected.hosted ? <p className="coding-hint">{language === 'java'
      ? <>Paste your complete <code>public class Main</code> with <code>public static void main(String[] args)</code>. Use <code>System.out.println</code> to print the result. </>
      : <>Paste the complete program, including its entry point. Read standard input and print to standard output. </>}
      This language uses {selected.provider}.</p>
      : language === 'python' ? <p className="coding-hint">Read with <code>input()</code> and print with <code>print()</code>.</p>
      : <p>Read from <code>input</code> and print with <code>console.log()</code>.</p>}
    <div className="coding-panes">
    <label className="coding-source"><span className="coding-pane-heading">Your code <small>{selected.file} · {code.length}/20000</small></span><textarea rows={13} maxLength={20000} value={code} disabled={disabled || running} onChange={e => { setResult(null); onChange(e.target.value); }}
      onKeyDown={e => {
        if ((e.ctrlKey || e.metaKey) && e.key === 'Enter' && !disabled && !running && code.trim()) {
          e.preventDefault();
          run('run');
        }
      }} spellCheck={false} className="coding-editor" placeholder="Write your solution here" /></label>
    <div className="coding-console">
    <label><span className="coding-pane-heading">Custom input <small>stdin</small></span><textarea rows={3} maxLength={5000} value={input} disabled={running} onChange={e => { setResult(null); setInput(e.target.value); }} /></label>
    {question.exampleInput != null && <dl className="coding-example"><dt>Sample input</dt><dd><code>{question.exampleInput}</code></dd>
      <dt>Expected output</dt><dd><code>{question.exampleOutput}</code></dd></dl>}
    <div className="coding-result" role="status">
      <h4>Program output</h4>
      {running && !active.current?.starter && <p>Processing…</p>}
      {result?.compiled && <p className="coding-pass">Compilation passed. Click Run code to execute your program and see its output.</p>}
      {result?.error && <p className="coding-error">{result.error}</p>}
      {result?.sample && !result.error && <p>{sampleMatches(result.output, question.exampleOutput) ? 'Sample test passed' : 'Sample test did not match'}</p>}
      {result?.compilerMessages && <><h5>Compiler diagnostics</h5><pre>{result.compilerMessages}</pre></>}
      {result?.programError && <><h5>Standard error</h5><pre>{result.programError}</pre></>}
      {result?.output != null && (result.output ? <pre>{result.output}</pre>
        : !result.error && <p>The program finished without printing anything. Add a print or standard-output statement, then run it again.</p>)}
      {!result && !running && <p>Compile or run your code to see the result.</p>}
    </div>
    </div>
    </div>
    <div className="coding-actions">
      <button type="button" className="btn-primary" disabled={!canRun || running || disabled || !code.trim()} onClick={() => run('run')}>{selected.hosted ? 'Compile & run' : 'Run code'}</button>
      {!selected.hosted && <button type="button" className="btn-secondary" disabled={!ready || running || disabled || !code.trim()} onClick={() => run('compile')}>Compile</button>}
      {question.exampleOutput != null && <button type="button" className="btn-secondary" disabled={!canRun || running || disabled || !code.trim()}
        onClick={() => run('sample')}>Run sample test</button>}
      {selected.template && !code.trim() && <button type="button" className="btn-secondary" disabled={disabled || running} onClick={() => onChange(selected.template)}>Insert starter code</button>}
      {selected.probe && <button type="button" className="btn-secondary" disabled={!canRun || running || disabled}
        onClick={() => run('starter')}>Test runner</button>}
    </div>
    {check && <p role="status">{check}</p>}
    {!selected.hosted && !ready && <p role="status">{runnerError || 'Starting the code runner…'}</p>}
    {!selected.hosted && (runnerError || result?.error?.includes('did not respond')) && <button type="button" className="btn-secondary" onClick={() => {
      setReady(false); setRunnerError(''); setResult(null); setFrameKey(key => key + 1);
    }}>Reload runner</button>}
    <iframe key={frameKey} ref={frame} title="Isolated code runner" srcDoc={runnerHtml}
      sandbox="allow-scripts" hidden />
  </section>;
}
