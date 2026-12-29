// Sends traffic to the service and prints how fast it answered. Run it with scripts/measure.sh.
import http from 'k6/http';
import exec from 'k6/execution';

const URL = 'http://service:8080/v1/products';
const PRODUCTS = 10000;
const TARGET = 500; // requests per second

// A conflict is a correct answer to a correction, so it isn't a failure.
http.setResponseCallback(http.expectedStatuses(200, 409));

// Sends a fixed number of requests per second, whether or not the service keeps up.
const steady = (run, startTime, seconds) => ({
  executor: 'constant-arrival-rate', exec: run, startTime: `${startTime}s`, duration: `${seconds}s`,
  rate: TARGET, timeUnit: '1s', preAllocatedVUs: 100, maxVUs: 300, gracefulStop: '3s',
});
// Sends the next request as soon as the last one is answered.
const nonstop = (run, users, startTime, seconds) => ({
  executor: 'constant-vus', exec: run, vus: users, startTime: `${startTime}s`, duration: `${seconds}s`,
  gracefulStop: '3s',
});

const scenarios = {
  warmup: nonstop('mix', 20, 0, 10), // Java is slow until it has warmed up, so this isn't reported
  see: steady('see', 11, 10),
  receive: steady('receive', 22, 10),
  correct: steady('correct', 33, 10),
  mix: steady('mix', 44, 10),
  mix_max: nonstop('mix', 50, 58, 10),
  history_one_user: nonstop('history', 1, 72, 5),
  history: steady('history', 78, 10),
};

const report = [
  ['See stock', 'see', 'see'],
  ['Receive stock', 'receive', 'receive'],
  ['Correct stock', 'correct', 'correct'],
  ['Mix', 'mix', null],
  ['Mix, as fast as possible', 'mix_max', null],
  ['View history, one user', 'history_one_user', 'history'],
  ['View history', 'history', 'history'],
];
const tags = (scenario, op) => (op ? `{scenario:${scenario},op:${op}}` : `{scenario:${scenario}}`);

// k6 only reports numbers per scenario if a threshold mentions them. These always pass.
const thresholds = {};
for (const [, scenario, op] of report) {
  thresholds[`http_req_duration${tags(scenario, op)}`] = ['max>=0'];
  thresholds[`http_reqs${tags(scenario, op)}`] = ['count>=0'];
  thresholds[`http_req_failed${tags(scenario, op)}`] = ['rate>=0'];
  thresholds[`dropped_iterations{scenario:${scenario}}`] = ['count>=0'];
}

export const options = { scenarios, thresholds, summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'] };

const anyProduct = () => `${URL}/${1 + Math.floor(Math.random() * PRODUCTS)}`;
const settings = (op) => ({
  tags: { op, name: op }, headers: { 'Content-Type': 'application/json', 'X-User-Id': 'load-test' },
});

export function see() {
  return http.get(`${anyProduct()}/stock`, settings('see'));
}

export function receive() {
  const requestKey = `${exec.scenario.name}-${exec.scenario.iterationInTest}`;
  http.post(`${anyProduct()}/receipts`, JSON.stringify({ quantity: 5, requestKey }), settings('receive'));
}

// Loads the stock first, as a real app would, to get the version.
export function correct() {
  const stock = see().json();
  const body = { newCount: stock.stockCount + 1, reason: 'Recounted', version: stock.version };
  http.post(`${URL}/${stock.productId}/corrections`, JSON.stringify(body), settings('correct'));
}

export function history() {
  http.get(`${anyProduct()}/stock-history`, settings('history'));
}

// 90% see stock, 8% receive, 2% correct.
export function mix() {
  const dice = Math.random();
  if (dice < 0.9) see();
  else if (dice < 0.98) receive();
  else correct();
}

export function handleSummary(data) {
  const ms = (value) => (value === undefined ? '-' : `${value.toFixed(1)} ms`);
  const lines = [
    '| What | Requests/second answered | p50 | p95 | p99 | Failed | Not sent (service too slow) |',
    '|---|---|---|---|---|---|---|',
  ];
  for (const [label, scenario, op] of report) {
    const value = (metric, name) => data.metrics[`${metric}${tags(scenario, op)}`]?.values[name];
    const dropped = data.metrics[`dropped_iterations{scenario:${scenario}}`]?.values.count || 0;
    const perSecond = (value('http_reqs', 'count') || 0) / parseInt(scenarios[scenario].duration, 10);
    const failed = 100 * (value('http_req_failed', 'rate') || 0);
    lines.push(`| ${label} | ${perSecond.toFixed(0)} | ${ms(value('http_req_duration', 'med'))} | `
      + `${ms(value('http_req_duration', 'p(95)'))} | ${ms(value('http_req_duration', 'p(99)'))} | `
      + `${failed.toFixed(1)}% | ${dropped} |`);
  }
  return { stdout: `\n${lines.join('\n')}\n` };
}
