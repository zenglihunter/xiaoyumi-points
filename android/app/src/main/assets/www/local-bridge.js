(function () {
  var RECORDS_DB = '31wBhRyyaBpk6OfqrGcvbG';
  var CUSTOM_DB = 'ETrma91OSUmaet0yvdVEJg';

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

  function sortRows(rows, sorts) {
    var list = rows.slice();
    if (!Array.isArray(sorts) || !sorts.length) return list;
    var s = sorts[0];
    var prop = s.property;
    var desc = s.direction === 'descending';
    list.sort(function (a, b) {
      var va = a[prop] == null ? '' : String(a[prop]);
      var vb = b[prop] == null ? '' : String(b[prop]);
      if (va === vb) return 0;
      return desc ? (va < vb ? 1 : -1) : (va > vb ? 1 : -1);
    });
    return list;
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
    }
  };

  window.__SMART_PAGE__ = {
    database: database,
    isLocalApp: true
  };
})();
