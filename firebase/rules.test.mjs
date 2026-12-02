import { after, before, test } from 'node:test';
import { readFile } from 'node:fs/promises';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDocFromServer, getDocs, serverTimestamp, setDoc } from 'firebase/firestore';

let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-today',
    firestore: { rules: await readFile(new URL('firestore.rules', import.meta.url), 'utf8') },
  });
});
after(async () => { await env?.cleanup(); });

const db = uid => uid ? env.authenticatedContext(uid).firestore() : env.unauthenticatedContext().firestore();
const board = (firestore, h) => doc(firestore, 'households', h, 'boards', 'current');
const household = (firestore, h) => doc(firestore, 'households', h);
const member = (firestore, h, uid) => doc(firestore, 'households', h, 'viewers', uid);
const snapshot = (revision, payload = '{}') => ({ revision, payload, updatedAt: serverTimestamp() });

test('owner alone grants access, viewer reads only, and revocation takes effect', async () => {
  const h = 'primary', owner = db('owner'), viewer = db('viewer'), stranger = db('stranger');
  await assertFails(setDoc(household(stranger, h), { ownerUid: 'owner' }));
  await assertSucceeds(setDoc(household(owner, h), { ownerUid: 'owner' }));
  await assertSucceeds(setDoc(household(owner, h), { ownerUid: 'owner' }));
  await assertSucceeds(setDoc(board(owner, h), snapshot(0)));
  await assertFails(getDocFromServer(board(db(), h)));
  await assertFails(getDocFromServer(board(viewer, h)));
  await assertFails(setDoc(member(viewer, h, 'viewer'), { approved: true }));
  await assertSucceeds(setDoc(member(owner, h, 'viewer'), { approved: true }));
  await assertSucceeds(setDoc(member(owner, h, 'viewer'), { approved: true }));
  await assertSucceeds(getDocFromServer(board(viewer, h)));
  await assertFails(getDocs(collection(viewer, 'households')));
  await assertFails(getDocs(collection(viewer, 'households', h, 'boards')));
  await assertFails(setDoc(board(viewer, h), snapshot(1)));
  await assertFails(setDoc(member(viewer, h, 'stranger'), { approved: true }));
  await assertFails(getDocFromServer(board(stranger, h)));
  await assertFails(setDoc(household(owner, h), { ownerUid: 'stranger' }));
  await assertSucceeds(deleteDoc(member(owner, h, 'viewer')));
  await assertFails(getDocFromServer(board(viewer, h)));
});

test('rules enforce revision, server timestamps, document fields and UTF-8 byte limit', async () => {
  const h = 'payload', owner = db('owner');
  await assertSucceeds(setDoc(household(owner, h), { ownerUid: 'owner' }));
  await assertFails(setDoc(board(owner, h), snapshot(1)));
  await assertFails(setDoc(board(owner, h), { ...snapshot(0), extra: true }));
  await assertFails(setDoc(board(owner, h), { ...snapshot(0), updatedAt: new Date(0) }));
  await assertFails(setDoc(board(owner, h), snapshot(0, 'é'.repeat(62_501))));
  await assertSucceeds(setDoc(board(owner, h), snapshot(0, 'é'.repeat(62_500))));
  await assertFails(setDoc(board(owner, h), snapshot(0)));
  await assertFails(setDoc(board(owner, h), snapshot(2)));
  await assertSucceeds(setDoc(board(owner, h), snapshot(1)));
});
