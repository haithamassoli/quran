/** Hands [file] to the browser's downloads. */
export function saveFile(file: Blob, name: string) {
  const link = document.createElement("a");
  link.download = name;
  link.href = URL.createObjectURL(file);
  link.click();
  // The download reads the address after the click, some browsers only once the reader has allowed it.
  setTimeout(() => URL.revokeObjectURL(link.href), 60000);
}

/** The reader's own calendar day, as YYYY-MM-DD, for a file's name. */
export function localDay(date: Date) {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}
