"use strict";
const UI = window.SessionUI;
const modelComboboxes = new Set();
let providerNames = new Map();
let modelControl,
  reasoningControl,
  providerControl,
  harnessControl,
  modeControl,
  providerDraft = null,
  harnesses = [],
  catalog = [],
  catalogLoaded = false,
  catalogPhase = "starting",
  catalogVersion = null,
  catalogTarget = null,
  catalogProviders = {},
  catalogInstance = null,
  catalogRequest = 0,
  settingsPending = false;
let catalogFlight = null,
  catalogAgain = false,
  catalogRetryTimer = null,
  catalogController = null;
let visibleIds = [],
  query = "",
  libraryToken = 0,
  listFlight = null,
  listAgain = false,
  retryTimer = null;
let syncNotice = "",
  availabilityNotice = "";
const base = "/admin/api/code";
const activeStatuses = new Set(["preparing", "running", "stopping"]);
const records = new Map();
const deleted = new Set();
const sends = new Set();
let codeSessionsApi,
  root,
  feed,
  epoch,
  connected = false,
  synchronized = false;
let desiredPath = null,
  selected = null,
  rendered = null,
  syncToken = 0,
  viewToken = 0;
let nextCursor = null,
  libraryLoading = false,
  notice = "",
  available = false;
let activeDialog = null;
let viewActive = false,
  activityKey = null,
  activityTimer = null;
