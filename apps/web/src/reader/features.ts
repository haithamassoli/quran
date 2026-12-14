// Use the very same split points when preparing offline access and when opening a feature.
export const loadListening = () => import("./listening").then((m) => m.Listening);
export const loadPractice = () => import("./practice").then((m) => m.Practice);
export const loadStudySheet = () => import("./study").then((m) => m.StudySheet);
export const loadTafsirPicker = () => import("./study").then((m) => m.TafsirPicker);
export const loadTafsirPage = () => import("./study").then((m) => m.TafsirPage);
export const loadIndexDrawer = () => import("./navigation").then((m) => m.IndexDrawer);
export const loadSearchSheet = () => import("./navigation").then((m) => m.SearchSheet);
export const loadAyahSheet = () => import("./navigation").then((m) => m.AyahSheet);
