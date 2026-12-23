(function () {
  var RECORDS_DB = 'points_records';
  var CUSTOM_DB = 'custom_items';

  var TYPE_OPTIONS = [
    { id: 'opt_gain', text: '加分' },
    { id: 'opt_use', text: '兑换扣分' }
  ];
  var ID_TO_TEXT = {};
  TYPE_OPTIONS.forEach(function (o) { ID_TO_TEXT[o.id] = o.text; });

  function storageKey(dbId) {
    return 'xiaoyumi_local_db_' + dbId;
  }

  function readRows(dbId) {
    try {
      var raw = null;
      if (window.AndroidBridge && typeof window.AndroidBridge.loadTable === 'function') {
        raw = window.AndroidBridge.loadTable(String(dbId));
      } else {
        raw = localStorage.getItem(storageKey(dbId));
      }
      if (!raw) return [];
      var arr = JSON.parse(raw);
      return Array.isArray(arr) ? arr : [];
    } catch (e) {
      console.error('[local-db] read failed:', e);
      return [];
    }
  }

  function writeRows(dbId, rows) {
    var json = JSON.stringify(rows);
    if (window.AndroidBridge && typeof window.AndroidBridge.saveTable === 'function') {
      var ok = window.AndroidBridge.saveTable(String(dbId), json);
      if (!ok) throw new Error('本地存储写入失败');
      return;
    }
    localStorage.setItem(storageKey(dbId), json);
  }

  function genId() {
    return 'rec_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 9);
  }

  function unwrapProps(props) {
    var out = {};
    if (!props || typeof props !== 'object') return out;
    Object.keys(props).forEach(function (k) {
      var v = props[k];
      if (v && typeof v === 'object' && !Array.isArray(v)) {
        if ('text' in v) {
          out[k] = v.text == null ? '' : String(v.text);
        } else if ('number' in v) {
          var n = Number(v.number);
          out[k] = isFinite(n) ? n : 0;
        } else if ('date' in v) {
          out[k] = v.date == null ? '' : String(v.date);
        } else if ('select' in v) {
          var sel = v.select;
          out[k] = ID_TO_TEXT[sel] || String(sel || '');
        } else {
          out[k] = v;
        }
      } else {
        out[k] = v;
      }
    });
    return out;
  }

  function compareDateValues(a, b) {
    var sa = a == null ? '' : String(a).trim();
    var sb = b == null ? '' : String(b).trim();
    // Compare wall-clock YYYY-MM-DDTHH:MM:SS first so mixed legacy 'Z' and local offset
    // timestamps stay consistent with what the UI renders, then break ties by epoch ms.
    var wa = sa.slice(0, 19);
    var wb = sb.slice(0, 19);
    if (wa !== wb) return wa < wb ? -1 : 1;
    var ta = Date.parse(sa);
    var tb = Date.parse(sb);
    if (isFinite(ta) && isFinite(tb) && ta !== tb) return ta < tb ? -1 : 1;
    return sa < sb ? -1 : (sa > sb ? 1 : 0);
  }

  function sortRows(rows, sorts) {
    var list = rows.slice();
    if (!Array.isArray(sorts) || !sorts.length) return list;
    var s = sorts[0];
    var prop = s.property;
    var desc = s.direction === 'descending';
    list.sort(function (a, b) {
      var cmp;
      if (prop === '日期') {
        cmp = compareDateValues(a[prop], b[prop]);
      } else {
        var va = a[prop] == null ? '' : String(a[prop]);
        var vb = b[prop] == null ? '' : String(b[prop]);
        cmp = va < vb ? -1 : (va > vb ? 1 : 0);
      }
      if (cmp === 0 && a._createdAt && b._createdAt) {
        cmp = a._createdAt < b._createdAt ? -1 : (a._createdAt > b._createdAt ? 1 : 0);
      }
      return desc ? -cmp : cmp;
    });
    return list;
  }

  function readKv(key, fallback) {
    try {
      var raw = null;
      if (window.AndroidBridge && typeof window.AndroidBridge.loadTable === 'function') {
        raw = window.AndroidBridge.loadTable(String(key));
      } else {
        raw = localStorage.getItem(storageKey(key));
      }
      if (!raw) return fallback;
      var parsed = JSON.parse(raw);
      if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
        return parsed;
      }
    } catch (e) {}
    return fallback;
  }

  function writeKv(key, obj) {
    var json = JSON.stringify(obj || {});
    if (window.AndroidBridge && typeof window.AndroidBridge.saveTable === 'function') {
      return !!window.AndroidBridge.saveTable(String(key), json);
    }
    try {
      localStorage.setItem(storageKey(key), json);
      return true;
    } catch (e) {
      return false;
    }
  }

  var database = {
    getSchema: function (params) {
      var dbId = params && params.databaseId;
      if (dbId === RECORDS_DB) {
        return Promise.resolve({
          properties: [
            { name: '事项', type: 'text', config: {} },
            { name: '类型', type: 'select', config: { options: TYPE_OPTIONS } },
            { name: '积分变动', type: 'number', config: {} },
            { name: '日期', type: 'date', config: {} }
          ]
        });
      }
      if (dbId === CUSTOM_DB) {
        return Promise.resolve({
          properties: [
            { name: '名称', type: 'text', config: {} },
            { name: '类型', type: 'text', config: {} },
            { name: '分值', type: 'number', config: {} }
          ]
        });
      }
      return Promise.resolve({ properties: [] });
    },

    query: function (params) {
      try {
        var dbId = params && params.databaseId;
        var rows = readRows(dbId);
        rows = sortRows(rows, params && params.sorts);
        return Promise.resolve({
          results: rows,
          hasMore: false,
          nextCursor: null
        });
      } catch (e) {
        return Promise.reject(e);
      }
    },

    addRecord: function (params) {
      try {
        var dbId = params && params.databaseId;
        var rows = readRows(dbId);
        var rec = unwrapProps(params && params.properties);
        rec._id = genId();
        rec._createdAt = new Date().toISOString();
        rows.push(rec);
        writeRows(dbId, rows);
        return Promise.resolve(rec);
      } catch (e) {
        return Promise.reject(e);
      }
    },

    restoreRecord: function (params) {
      try {
        var dbId = params && params.databaseId;
        var record = params && params.record;
        if (!record || typeof record !== 'object') {
          return Promise.reject(new Error('无效记录'));
        }
        var rows = readRows(dbId);
        var copy = Object.assign({}, record);
        if (!copy._id) copy._id = genId();
        // Avoid duplicating if the same _id somehow already exists
        rows = rows.filter(function (r) { return r._id !== copy._id; });
        rows.push(copy);
        writeRows(dbId, rows);
        return Promise.resolve(copy);
      } catch (e) {
        return Promise.reject(e);
      }
    },

    replaceAll: function (params) {
      try {
        var dbId = params && params.databaseId;
        var list = Array.isArray(params && params.records) ? params.records : [];
        var clean = list.map(function (r) {
          var copy = Object.assign({}, r);
          if (!copy._id) copy._id = genId();
          if (!copy._createdAt) copy._createdAt = new Date().toISOString();
          return copy;
        });
        writeRows(dbId, clean);
        return Promise.resolve({ count: clean.length });
      } catch (e) {
        return Promise.reject(e);
      }
    },

    updateRecord: function (params) {
      try {
        var dbId = params && params.databaseId;
        var recordId = params && params.recordId;
        var rows = readRows(dbId);
        var patch = unwrapProps(params && params.properties);
        var updated = null;
        for (var i = 0; i < rows.length; i++) {
          if (rows[i]._id === recordId) {
            Object.keys(patch).forEach(function (k) {
              rows[i][k] = patch[k];
            });
            rows[i]._updatedAt = new Date().toISOString();
            updated = rows[i];
            break;
          }
        }
        if (!updated) return Promise.reject(new Error('记录不存在'));
        writeRows(dbId, rows);
        return Promise.resolve(updated);
      } catch (e) {
        return Promise.reject(e);
      }
    },

    deleteRecord: function (params) {
      try {
        var dbId = params && params.databaseId;
        var recordId = params && params.recordId;
        var rows = readRows(dbId);
        var next = rows.filter(function (r) { return r._id !== recordId; });
        writeRows(dbId, next);
        return Promise.resolve({ deleted: true, _id: recordId });
      } catch (e) {
        return Promise.reject(e);
      }
    },

    readKv: readKv,
    writeKv: writeKv
  };

  window.LocalDB = database;
})();
