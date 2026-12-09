/**
 * Petit carillon de notification généré par le navigateur (Web Audio) : aucun fichier son à charger.
 * Les navigateurs bloquent le son tant que l'utilisateur n'a pas cliqué une fois dans la page :
 * on « déverrouille » l'audio au premier clic.
 */
let ctx = null;
let muted = false;
try { muted = window.localStorage.getItem('admin.sound') === 'off'; } catch { /* stockage indisponible */ }

function context() {
  if (!ctx) {
    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    if (!AudioCtx) return null;
    ctx = new AudioCtx();
  }
  return ctx;
}

if (typeof window !== 'undefined') {
  const unlock = () => { context()?.resume(); window.removeEventListener('pointerdown', unlock); };
  window.addEventListener('pointerdown', unlock);
}

export const isMuted = () => muted;
export function setMuted(value) {
  muted = value;
  try { window.localStorage.setItem('admin.sound', value ? 'off' : 'on'); } catch { /* ignoré */ }
}

/** Deux notes montantes, douces (enveloppe pour éviter les clics). `urgent` : trois notes plus aiguës. */
export function playChime(urgent = false) {
  if (muted) return;
  const audio = context();
  if (!audio || audio.state !== 'running') return;
  const notes = urgent ? [784, 988, 1175] : [660, 880];
  notes.forEach((freq, i) => {
    const t = audio.currentTime + i * 0.13;
    const osc = audio.createOscillator();
    const gain = audio.createGain();
    osc.type = 'sine';
    osc.frequency.value = freq;
    gain.gain.setValueAtTime(0, t);
    gain.gain.linearRampToValueAtTime(0.18, t + 0.02);
    gain.gain.exponentialRampToValueAtTime(0.001, t + 0.35);
    osc.connect(gain).connect(audio.destination);
    osc.start(t);
    osc.stop(t + 0.4);
  });
}
