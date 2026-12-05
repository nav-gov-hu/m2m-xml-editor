// Futtatas: node nav-xsd-parser-tool-web/src/test/js/login-authentication.test.cjs
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const script = fs.readFileSync(path.resolve(__dirname, '../../main/resources/static/js/pages/login-authentication.js'), 'utf8');

async function check(endpoint, expected) {
  const buttons = ['LOCAL', 'ACTIVE_DIRECTORY'].map(provider => ({
    dataset: { provider },
    classList: { toggle() {} },
    setAttribute() {},
    addEventListener(_type, callback) { this.click = callback; }
  }));
  const tabs = { hidden: true, querySelectorAll: () => buttons };
  const choice = { value: 'LOCAL' };
  const status = { hidden: true, textContent: '' };
  const document = { getElementById: name => ({
    loginAuthTabs: tabs,
    loginAuthenticationProvider: choice,
    loginAuthStatus: status
  })[name] };
  const fetch = async (url, opts) => {
    assert.equal(url, '/api/security/mode');
    assert.equal(opts.cache, 'no-store');
    if (endpoint instanceof Error) throw endpoint;
    return { ok: endpoint.ok !== false, json: async () => endpoint.data };
  };
  vm.runInNewContext(script, { document, fetch });
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(tabs.hidden, expected.tabsHidden);
  assert.equal(status.hidden, expected.statusHidden);
  assert.equal(choice.value, 'LOCAL');
  if (!tabs.hidden) {
    buttons[1].click();
    assert.equal(choice.value, 'ACTIVE_DIRECTORY');
    buttons[0].click();
    assert.equal(choice.value, 'LOCAL');
  }
}
(async () => {
  await check({data:{activeDirectoryEnabled:true}}, {tabsHidden:false,statusHidden:true});
  await check({data:{activeDirectoryEnabled:false}}, {tabsHidden:true,statusHidden:true});
  await check({ok:false}, {tabsHidden:true,statusHidden:false});
  await check(new Error('offline'), {tabsHidden:true,statusHidden:false});
  console.log('OK: AD enabled, disabled, HTTP error and network error');
})().catch(err => { console.error(err); process.exitCode = 1; });
