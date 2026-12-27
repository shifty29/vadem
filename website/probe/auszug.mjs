// Prüft den Auszug so, wie ihn der Browser macht, und schreibt ihn gepackt für die Prüfung des Dienstes daneben.
import { readFileSync, writeFileSync } from 'node:fs';
import { gzipSync } from 'node:zlib';
import { Auszug, lies, regeln } from '../statisch/mitmachen.js';

const [, , quelle, ziel] = process.argv;
const auszug = new Auszug(regeln(readFileSync('website/out/statisch/auszug.txt', 'utf8')));
await lies(new Blob([readFileSync(quelle)]), auszug);
const zeilen = auszug.fertig();
if (process.argv.includes('zeigen')) console.log(zeilen.join('\n'));
if (quelle.endsWith('probe/client.txt')) {
  const text = zeilen.join('\n');
  const erwartet = [
    '2000/01/01 00:00:00 1 a [INFO Client 1] Generating level 1 area "G1_1" with seed 101',
    '2000/01/01 00:04:57 1 a [INFO Client 1] : Figur1 (Ranger) is now level 2',
    '2000/01/01 00:05:07 1 a [INFO Client 1] The Bloated Miller: Saw you in half!',
    '2000/01/01 00:05:57 1 a [INFO Client 1] : Figur1 has been slain.',
    '2000/01/01 00:06:27 1 a [INFO Client 1] : Figur2 has been slain.',
    '2000/01/01 00:06:57 1 a [INFO Client 1] Generating level 55 area "G5_15" with seed 102',
    '2000/01/01 00:07:27 1 a [INFO Client 1] Magnus: Ihr kommt hier nicht vorbei!',
    '2000/01/01 00:07:57 1 a [INFO Client 1] : You have received 2 Passive Skill Points.',
    '2000/01/01 00:08:07 1 a [INFO Client 1] : Figur1 has received +30 to [Spirit|Spirit]',
    '2000/01/01 00:08:17 1 a [INFO Client 1] Successfully allocated passive skill id: projectiles18, name: Projectile Damage',
    '2000/01/01 06:08:17 1 a [INFO Client 1] Una: The way is open.',
    '2000/01/01 06:08:18 1 a [INFO Client 1] The King in the Mists: <i>{Ko leor}... traveller.',
  ].join('\n');
  if (text !== erwartet) throw new Error('Auszug anders als erwartet:\n' + text);
  for (const geheim of ['Heldin', 'Fremder', 'Partner', 'Gilde', 'Musterstadt', 'Echtername', 'NVIDIA', '203.0', '2026', 'Altername', '@', 'http'])
    if (text.toLowerCase().includes(geheim.toLowerCase())) throw new Error('Im Auszug steht noch: ' + geheim);
}
if (ziel) writeFileSync(ziel, gzipSync(zeilen.join('\n') + '\n'));
console.log(`ok  Auszug: ${zeilen.length} von ${auszug.gelesen} Zeilen`);
