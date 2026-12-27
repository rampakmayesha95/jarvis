// The quick copy of your data on this device (IndexedDB).
let opening;
function open() {
  return opening ??= new Promise((ok, no) => {
    const r = indexedDB.open('jarvis', 1);
    r.onupgradeneeded = () => { r.result.createObjectStore('kv'); r.result.createObjectStore('ops', { keyPath: 'seq', autoIncrement: true }); };
    r.onsuccess = () => { r.result.onversionchange = () => { r.result.close(); opening = null; }; ok(r.result); };
    r.onerror = () => { opening = null; no(r.error); };
  });
}
async function tx(mode, work) {
  const db = await open();
  return new Promise((ok, no) => {
    const t = db.transaction(['kv', 'ops'], mode); let out;
    t.oncomplete = () => ok(out && 'result' in out ? out.result : undefined);
    t.onabort = t.onerror = () => no(t.error || new Error('Could not save on this device'));
    out = work(t.objectStore('kv'), t.objectStore('ops'));
  });
}
export const get = key => tx('readonly', kv => kv.get(key));
export const put = (key, value) => tx('readwrite', kv => { kv.put(value, key); });
export const ops = () => tx('readonly', (_, o) => o.getAll());
export const addOps = list => tx('readwrite', (_, o) => { list.forEach(x => o.add(x)); });
export const putOp = op => tx('readwrite', (_, o) => { o.put(op); });
// Everything in one step, so closing the app half way cannot lose or repeat a change.
export const finishOp = (seq, more = []) => tx('readwrite', (kv, o) => { o.delete(seq); more.forEach(x => o.add(x)); });
export async function wipe() {
  await tx('readwrite', (kv, o) => { kv.clear(); o.clear(); });
}
