/*
 * Copyright (C) 2020 Timo Lüttig <runnerup@tluettig.de>
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.runnerup.export;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import java.io.IOException;
import java.io.StringWriter;
import java.util.Calendar;
import java.util.TimeZone;
import okhttp3.Call;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.runnerup.R;
import org.runnerup.common.util.Constants;
import org.runnerup.db.PathSimplifier;
import org.runnerup.export.format.ExportOptions;
import org.runnerup.export.format.GPX;
import org.runnerup.util.Encryption;
import org.runnerup.util.FileNameHelper;
import org.runnerup.workout.FileFormats;
import org.runnerup.workout.Sport;

/** Uploads to Endurain with an API key that needs only the {@code activities:upload} scope. */
public class EndurainSynchronizer extends DefaultSynchronizer {

  public static final String NAME = "Endurain";

  private static final String UPLOAD_URL_PATH = "/api/v1/activities/upload";
  private static final String API_KEY_HEADER = "X-API-Key";
  // An import takes about a second; one still running after this counts as accepted, as before.
  private static final long IMPORT_WAIT_MS = 30_000;
  // Each failed import met again gets a new key; this bounds the uploads one sync makes.
  private static final int MAX_FAILED_IMPORTS = 3;
  private static final String JOB_SUCCEEDED = "succeeded";
  private static final String JOB_FAILED = "failed";

  private long id = 0;

  private PathSimplifier simplifier;
  private String url;
  private String apiKey;
  private boolean hasCorrectConfig;

  public EndurainSynchronizer() {
    super();
  }

  public EndurainSynchronizer(PathSimplifier simplifier) {
    this();
    this.simplifier = simplifier;
  }

  @Override
  public long getId() {
    return id;
  }

  @NonNull
  @Override
  public String getName() {
    return NAME;
  }

  @Override
  public String getPublicUrl() {
    if (url == null || url.isEmpty()) {
      return "https://your-endurain.local:98";
    }
    return url;
  }

  @Override
  public int getIconId() {
    return R.drawable.service_endurain;
  }

  @StringRes
  @Override
  public int getAuthNotice() {
    return org.runnerup.common.R.string.Endurain_auth_notice;
  }

  @Override
  public void init(ContentValues config) {
    id = config.getAsLong("_id");
    String authConfig = config.getAsString(Constants.DB.ACCOUNT.AUTH_CONFIG);
    if (authConfig != null) {
      try {
        JSONObject tmp = new JSONObject(authConfig);
        // Accounts saved with username/password have no api_key, so the next sync asks for one.
        url = normalizeUrl(tmp.optString(Constants.DB.ACCOUNT.URL, null));
        apiKey = tmp.optString("api_key", null);
        hasCorrectConfig = tmp.optBoolean("hasCorrectConfig", false);
      } catch (JSONException e) {
        e.printStackTrace();
      }
    }
  }

  static String normalizeUrl(String raw) {
    if (raw == null) {
      return null;
    }
    String u = raw.trim();
    while (u.endsWith("/")) {
      u = u.substring(0, u.length() - 1);
    }
    if (u.isEmpty()) {
      return null;
    }
    // An address typed without a scheme would fail the key test without a message.
    return u.contains("://") ? u : "https://" + u;
  }

  @Override
  public boolean isConfigured() {
    return !TextUtils.isEmpty(url) && !TextUtils.isEmpty(apiKey) && hasCorrectConfig;
  }

  @NonNull
  @Override
  public String getAuthConfig() {
    JSONObject tmp = new JSONObject();
    try {
      tmp.put(Constants.DB.ACCOUNT.URL, url);
      tmp.put("api_key", apiKey);
      tmp.put("hasCorrectConfig", hasCorrectConfig);
    } catch (JSONException e) {
      e.printStackTrace();
    }
    return tmp.toString();
  }

  @Override
  public void reset() {
    url = null;
    apiKey = null;
    hasCorrectConfig = false;
  }

  private static Status needAuth() {
    Status s = Status.NEED_AUTH;
    s.authMethod = AuthMethod.URL_API_KEY;
    return s;
  }

  @NonNull
  @Override
  public Status connect() {
    if (TextUtils.isEmpty(url) || TextUtils.isEmpty(apiKey)) {
      return needAuth();
    }
    if (hasCorrectConfig) {
      return Status.OK;
    }

    // Test the key with an upload without a file: Endurain checks the key before the body, so 422
    // means the key is good, 401/403 that it is wrong or lacks the scope.
    RequestBody probe =
        new MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("probe", "1")
            .build();
    try (Response response = newUploadCall(probe, null).execute()) {
      int code = response.code();
      if (code == 422) {
        hasCorrectConfig = true;
        return Status.OK;
      }
      Log.w(getName(), "Key test answered HTTP " + code);
      return Status.ERROR;
    } catch (IOException | IllegalArgumentException e) {
      // IllegalArgumentException: the address is not a valid http(s) URL.
      Log.e(getName(), "Key test failed: ", e);
      Status s = Status.ERROR;
      s.ex = e;
      return s;
    }
  }

  private Call newUploadCall(RequestBody body, String idempotencyKey) {
    Request.Builder request = new Request.Builder().url(url + UPLOAD_URL_PATH).post(body);
    if (idempotencyKey != null) {
      // A Structured Field String: Endurain 0.22 refuses a bare token with 400; older releases keep
      // the quotes as part of the key.
      request.header("Idempotency-Key", "\"" + idempotencyKey + "\"");
    }
    return getClient().newCall(request.build());
  }

  private OkHttpClient getClient() {
    return new OkHttpClient()
        .newBuilder()
        .addInterceptor(
            chain ->
                chain.proceed(chain.request().newBuilder().header(API_KEY_HEADER, apiKey).build()))
        .build();
  }

  @NonNull
  @Override
  public Status upload(SQLiteDatabase db, final long mID) {
    Status s = connect();
    if (s != Status.OK) {
      return s;
    }

    Sport sport = Sport.RUNNING;
    long startTime = 0;

    try {
      String[] columns = {
        Constants.DB.ACTIVITY.SPORT, Constants.DB.ACTIVITY.START_TIME,
      };
      try (Cursor c =
          db.query(Constants.DB.ACTIVITY.TABLE, columns, "_id = " + mID, null, null, null, null)) {
        if (c.moveToFirst()) {
          sport = Sport.valueOf(c.getInt(0));
          startTime = c.getLong(1);
        }
      }

      String fileBase = FileNameHelper.getExportFileNameWithModel(startTime, sport.TapiriikType());

      GPX gpx = new GPX(db, ExportOptions.getDefault(), simplifier);
      gpx.setTrackType(activityType(sport));
      // Endurain shows the track name as the activity's title.
      gpx.setTrackName(activityName(sport, startTime, TimeZone.getDefault()));
      StringWriter writer = new StringWriter();
      gpx.export(mID, writer);
      // A retry returns the first import instead of importing twice. Hash the file, not just the
      // activity: Endurain refuses a key reused with a different file, e.g. after an edit.
      String idempotencyKey =
          "runnerup-" + mID + "-" + Encryption.toHex(Encryption.SHA1(writer.toString()));
      s = uploadFile(writer, fileBase, FileFormats.GPX.getValue(), idempotencyKey);
    } catch (Exception e) {
      Log.e(getName(), "Error uploading, exception: ", e);
      s = Status.ERROR;
      s.ex = e;
    }
    return s;
  }

  /**
   * The sport name Endurain reads from the GPX {@code <type>}. The GPX default sends walks as
   * "Running", and Endurain has no orienteering.
   */
  static String activityType(Sport sport) {
    switch (sport) {
      case RUNNING:
      case ORIENTEERING:
        return "running";
      case WALKING:
        return "walking";
      case BIKING:
        return "cycling";
      case STATIONARY_BIKE:
        return "indoor_cycling";
      case TREADMILL:
        return "treadmill";
      case GYM:
        return "strength_training";
      default:
        return "workout";
    }
  }

  /**
   * A title such as "Evening Run" from the sport and the local start time. English, like the track
   * name it replaces.
   */
  static String activityName(Sport sport, long startTimeSeconds, TimeZone timeZone) {
    Calendar start = Calendar.getInstance(timeZone);
    start.setTimeInMillis(startTimeSeconds * 1000);
    return timeOfDay(start.get(Calendar.HOUR_OF_DAY)) + " " + sportTitle(sport);
  }

  static String timeOfDay(int hour) {
    if (hour >= 5 && hour < 12) {
      return "Morning";
    }
    if (hour >= 12 && hour < 17) {
      return "Afternoon";
    }
    if (hour >= 17 && hour < 21) {
      return "Evening";
    }
    return "Night";
  }

  static String sportTitle(Sport sport) {
    if (sport == null) {
      return "Workout";
    }
    switch (sport) {
      case RUNNING:
        return "Run";
      case TREADMILL:
        return "Treadmill Run";
      case BIKING:
        return "Ride";
      case STATIONARY_BIKE:
        return "Indoor Ride";
      case WALKING:
        return "Walk";
      case ORIENTEERING:
        return "Orienteering";
      case GYM:
        return "Gym Workout";
      default:
        return "Workout";
    }
  }

  private Status uploadFile(
      StringWriter writer, String fileBase, String fileExt, String idempotencyKey) {
    String key = idempotencyKey;
    for (int failed = 0; failed <= MAX_FAILED_IMPORTS; failed++) {
      RequestBody requestBody =
          new MultipartBody.Builder()
              .setType(MultipartBody.FORM)
              .addFormDataPart(
                  "file",
                  (fileBase.replace("/", "") + fileExt),
                  RequestBody.create(
                      writer.toString(), MediaType.parse("application/" + fileExt + "+xml")))
              .build();

      JSONObject job;
      HttpUrl jobUrl;
      try (Response response = newUploadCall(requestBody, key).execute()) {
        int code = response.code();
        if (code == 401 || code == 403) {
          hasCorrectConfig = false;
          return needAuth();
        }
        if (!response.isSuccessful()) {
          Log.w(getName(), "Upload answered HTTP " + code);
          return Status.ERROR;
        }
        job = readJob(response);
        String location = response.header("Content-Location");
        jobUrl = location == null ? null : response.request().url().resolve(location);
      } catch (IOException | IllegalArgumentException e) {
        Log.e(getName(), "Upload failed: ", e);
        Status s = Status.ERROR;
        s.ex = e;
        return s;
      }

      // A failed import keeps its key, so Endurain answers a retry with the failed job: upload
      // again under a key of its own, so a retry can import.
      if (job != null && JOB_FAILED.equals(job.optString("status"))) {
        key = retryKey(idempotencyKey, job.optString("id"));
        continue;
      }
      return awaitImport(job, jobUrl);
    }
    Log.w(getName(), "Upload met " + MAX_FAILED_IMPORTS + " failed imports");
    return Status.ERROR;
  }

  static String retryKey(String idempotencyKey, String failedJobId) {
    return idempotencyKey + "-" + failedJobId;
  }

  private static JSONObject readJob(Response response) {
    ResponseBody body = response.body();
    try {
      return body == null ? null : new JSONObject(body.string());
    } catch (IOException | JSONException e) {
      return null;
    }
  }

  /**
   * Polls the import job until it ends, as {@code GET /api/v1/jobs/{id}} allows with {@code
   * activities:upload}. Endurain before 0.21 names no job, so its upload stays accepted.
   */
  private Status awaitImport(JSONObject job, HttpUrl jobUrl) {
    long deadline = SystemClock.elapsedRealtime() + IMPORT_WAIT_MS;
    while (job != null
        && jobUrl != null
        && !isFinished(job.optString("status"))
        && SystemClock.elapsedRealtime() < deadline) {
      try {
        Thread.sleep(1000);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        break;
      }
      try (Response response =
          getClient().newCall(new Request.Builder().url(jobUrl).get().build()).execute()) {
        if (!response.isSuccessful()) {
          Log.w(getName(), "Import job answered HTTP " + response.code());
          break;
        }
        job = readJob(response);
      } catch (IOException e) {
        Log.w(getName(), "Import job poll failed: ", e);
        break;
      }
    }

    String status = job == null ? "" : job.optString("status");
    if (JOB_FAILED.equals(status)) {
      Log.w(getName(), "Import failed: " + job.optString("error_code"));
      return Status.ERROR;
    }
    Status s = Status.OK;
    s.externalId = null;
    s.externalIdStatus = ExternalIdStatus.NONE;
    JSONArray ids = JOB_SUCCEEDED.equals(status) ? job.optJSONArray("activity_ids") : null;
    if (ids != null && ids.length() > 0) {
      s.externalId = ids.optString(0);
      s.externalIdStatus = ExternalIdStatus.OK;
    }
    return s;
  }

  static boolean isFinished(String jobStatus) {
    return JOB_SUCCEEDED.equals(jobStatus) || JOB_FAILED.equals(jobStatus);
  }

  @Override
  public String getActivityUrl(String externalId) {
    if (url == null || TextUtils.isEmpty(externalId)) {
      return null;
    }
    return url + "/activity/" + externalId;
  }

  @Override
  public boolean checkSupport(Feature f) {
    switch (f) {
      case UPLOAD:
        return true;
      default:
        return false;
    }
  }
}
