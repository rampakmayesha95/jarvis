// Writes the message that hands an assignment to a new Claude chat.
export const ASK = 'Read everything below and open every file first. Tell me in simple words what the assignment wants. Then help me do it step by step. Ask me if something is missing, and do not guess.';
export const openLink = f => (f.kind === 'doc' ? `https://docs.google.com/document/d/${f.id}/edit` : f.kind === 'sheet' ? `https://docs.google.com/spreadsheets/d/${f.id}/edit` : `https://drive.google.com/file/d/${f.id}/view`);
const list = (title, l) => (l.length ? `${title}\n${l.join('\n')}` : '');
export function message({ ask, name, course, due, takes, team, web, text, given, mine, links, failed, answer }) {
  return [ask, `Assignment: ${name}${course ? `\nCourse: ${course}` : ''}\nDue: ${due || 'not stated'}${takes ? `\nHand in as: ${takes}` : ''}${team ? '\nThis is group work.' : ''}\nSpectrum page (needs my sign-in): ${web}`,
    text && `Instructions from my lecturer:\n${text}`, list('Files from my lecturer, in my Google Drive:', given.map(f => `- ${f.name}: ${openLink(f)}`)), list('My work so far, in my Google Drive:', mine.map(f => `- ${f.name}: ${openLink(f)}`)), answer && `My typed answer so far:\n${answer}`,
    list('Links in the instructions:', links.map(l => `- ${l.name}: ${l.url}`)), list('Files that could not be added:', failed.map(n => `- ${n}`)), given.length || mine.length ? 'Use the Google Drive connector to open the files. If one does not open, tell me which.' : ''].filter(Boolean).join('\n\n');
}
export const newChat = text => 'https://claude.ai/new?q=' + encodeURIComponent(text);
