import { after, before, test } from 'node:test';
import { readFile } from 'node:fs/promises';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDocFromServer, getDocs, serverTimestamp, setDoc, updateDoc, writeBatch } from 'firebase/firestore';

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

const pairing = (firestore, id) => doc(firestore, 'pairingRequests', id);
test('temporary pairing requires authenticated creation, owner approval, and prevents replay', async () => {
  const h = 'pairing-house', id = 'a'.repeat(32);
  const owner = db('pair-owner'), display = db('pair-display'), stranger = db('pair-stranger');
  const request = { viewerUid: 'pair-display', createdAt: serverTimestamp() };
  await assertSucceeds(setDoc(household(owner, h), { ownerUid: 'pair-owner' }));
  await assertSucceeds(setDoc(board(owner, h), snapshot(0)));
  await assertFails(setDoc(pairing(db(), id), request));
  await assertFails(setDoc(pairing(stranger, id), request));
  await assertFails(setDoc(pairing(display, 'short'), request));
  await assertFails(setDoc(pairing(display, id), { ...request, household: h }));
  await assertSucceeds(setDoc(pairing(display, id), request));
  await assertFails(getDocs(collection(owner, 'pairingRequests')));
  await assertFails(getDocFromServer(pairing(db(), id)));
  await assertSucceeds(getDocFromServer(pairing(owner, id)));
  await assertFails(getDocFromServer(board(display, h)));
  await assertFails(updateDoc(pairing(display, id), { household: h }));
  await assertFails(updateDoc(pairing(stranger, id), { household: h }));
  await assertFails(updateDoc(pairing(owner, id), { household: h }));
  const batch = writeBatch(owner);
  batch.set(member(owner, h, 'pair-display'), { approved: true });
  batch.update(pairing(owner, id), { household: h });
  await assertSucceeds(batch.commit());
  const result = await assertSucceeds(getDocFromServer(pairing(display, id)));
  if (result.data().household !== h) throw Error('Unexpected household');
  await assertFails(getDocFromServer(pairing(stranger, id)));
  await assertSucceeds(getDocFromServer(board(display, h)));
  await assertFails(updateDoc(pairing(owner, id), { household: h }));
  await assertFails(deleteDoc(pairing(stranger, id)));
  await assertSucceeds(deleteDoc(member(owner, h, 'pair-display')));
  await assertFails(getDocFromServer(board(display, h)));
  await assertSucceeds(deleteDoc(pairing(display, id)));
});

test('expired requests cannot be approved and cancelled requests cannot be recreated by owners', async () => {
  const h = 'expired-house', id = 'b'.repeat(32), cancelled = 'c'.repeat(32);
  const owner = db('expiry-owner'), display = db('expiry-display');
  await assertSucceeds(setDoc(household(owner, h), { ownerUid: 'expiry-owner' }));
  await env.withSecurityRulesDisabled(async context => {
    await setDoc(pairing(context.firestore(), id), { viewerUid: 'expiry-display', createdAt: new Date(Date.now() - 660000) });
  });
  await assertFails(getDocFromServer(pairing(owner, id)));
  const expiredBatch = writeBatch(owner);
  expiredBatch.set(member(owner, h, 'expiry-display'), { approved: true });
  expiredBatch.update(pairing(owner, id), { household: h });
  await assertFails(expiredBatch.commit());
  await assertSucceeds(setDoc(pairing(display, cancelled), { viewerUid: 'expiry-display', createdAt: serverTimestamp() }));
  await assertSucceeds(deleteDoc(pairing(display, cancelled)));
  await assertFails(setDoc(pairing(owner, cancelled), { viewerUid: 'expiry-display', createdAt: serverTimestamp() }));
  const cancelledBatch = writeBatch(owner);
  cancelledBatch.set(member(owner, h, 'expiry-display'), { approved: true });
  cancelledBatch.update(pairing(owner, cancelled), { household: h });
  await assertFails(cancelledBatch.commit());
});

test('one display can switch between separately approved owners and old access can be revoked', async () => {
  const display = db('switch-display');
  for (const [h, uid, id] of [
    ['switch-first', 'switch-owner-one', 'd'.repeat(32)],
    ['switch-second', 'switch-owner-two', 'e'.repeat(32)],
  ]) {
    const owner = db(uid);
    await assertSucceeds(setDoc(household(owner, h), { ownerUid: uid }));
    await assertSucceeds(setDoc(board(owner, h), snapshot(0, h)));
    await assertFails(getDocFromServer(board(display, h)));
    await assertSucceeds(setDoc(pairing(display, id), { viewerUid: 'switch-display', createdAt: serverTimestamp() }));
    const approval = writeBatch(owner);
    approval.set(member(owner, h, 'switch-display'), { approved: true });
    approval.update(pairing(owner, id), { household: h });
    await assertSucceeds(approval.commit());
    const discovered = await assertSucceeds(getDocFromServer(pairing(display, id)));
    const result = await assertSucceeds(getDocFromServer(board(display, discovered.data().household)));
    if (result.data().payload !== h) throw Error('Wrong household board');
    await assertSucceeds(deleteDoc(pairing(display, id)));
  }
  await assertSucceeds(deleteDoc(member(db('switch-owner-one'), 'switch-first', 'switch-display')));
  await assertFails(getDocFromServer(board(display, 'switch-first')));
  await assertSucceeds(getDocFromServer(board(display, 'switch-second')));
});
