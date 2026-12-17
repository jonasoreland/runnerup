/*
 * Copyright (C) 2024 gerhard.nospam@gmail.com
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
import android.util.Log;
import android.util.Pair;
import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import java.io.IOException;
import java.io.OutputStream;
import java.io.StringWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.runnerup.R;
import org.runnerup.common.util.Constants;
import org.runnerup.common.util.Constants.DB;
import org.runnerup.db.PathSimplifier;
import org.runnerup.export.format.ExportOptions;
import org.runnerup.export.format.GPX;
import org.runnerup.export.format.TCX;
import org.runnerup.export.util.SyncHelper;
import org.runnerup.util.FileNameHelper;
import org.runnerup.workout.FileFormats;
import org.runnerup.workout.Sport;

/**
 * Export activities to a GitHub repository. Each upload creates a new commit with the activity
 * files (TCX and/or GPX). Optionally the commit is made on a new branch, named after the date of
 * the upload (with an optional prefix).
 */
public class GitHubSynchronizer extends DefaultSynchronizer {

  public static final String NAME = "GitHub";
  private static final String PUBLIC_URL = "https://github.com";
  private static final String API_URL = "https://api.github.com";
  private static final String API_VERSION = "2022-11-28";
  private static final String DATE_FORMAT_STRING = "yyyy-MM-dd";
  private static final String DEFAULT_DIRECTORY = "RunnerUp";

  private long id = 0;
  private String token = null;
  private String repo = null; // owner/repository
  private String directory = DEFAULT_DIRECTORY; // in repository, empty = root
  private boolean newBranch = false;
  private String branchPrefix = "";
  private FileFormats mFormat;
  private final PathSimplifier simplifier;

  GitHubSynchronizer(PathSimplifier simplifier) {
    this.simplifier = simplifier;
  }

  @DrawableRes
  @Override
  public int getIconId() {
    return R.drawable.service_github;
  }

  @ColorRes
  @Override
  public int getColorId() {
    return R.color.serviceDefault;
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
    if (repo != null) {
      return PUBLIC_URL + "/" + repo;
    }
    return PUBLIC_URL;
  }

  @Override
  public void init(ContentValues config) {
    String authConfig = config.getAsString(DB.ACCOUNT.AUTH_CONFIG);
    if (authConfig != null) {
      try {
        mFormat = new FileFormats(config.getAsString(DB.ACCOUNT.FORMAT));
        JSONObject tmp = new JSONObject(authConfig);
        parseAuthData(tmp);
      } catch (Exception e) {
        e.printStackTrace();
      }
    }
    id = config.getAsLong("_id");
  }

  @NonNull
  @Override
  public String getAuthConfig() {
    JSONObject tmp = new JSONObject();
    try {
      tmp.put("token", token == null ? "" : token);
      tmp.put("repo", repo == null ? "" : repo);
      tmp.put("directory", directory == null ? DEFAULT_DIRECTORY : directory);
      tmp.put("new_branch", newBranch);
      tmp.put("branch_prefix", branchPrefix == null ? "" : branchPrefix);
    } catch (JSONException e) {
      e.printStackTrace();
    }
    return tmp.toString();
  }

  private Status parseAuthData(JSONObject obj) {
    try {
      String repoStr = obj.optString("repo", "");
      repo = parseRepo(repoStr);
      token = obj.optString("token", null);
      directory = sanitizePath(obj.optString("directory", DEFAULT_DIRECTORY));
      newBranch = obj.optBoolean("new_branch", false);
      branchPrefix = obj.optString("branch_prefix", "");
      return Status.OK;
    } catch (Exception e) {
      e.printStackTrace();
    }
    return Status.ERROR;
  }

  /**
   * Normalize a repository, either "owner/repository" or a GitHub URL
   *
   * @param repoStr the raw input
   * @return "owner/repository" or null if not parseable
   */
  static String parseRepo(String repoStr) {
    if (repoStr == null) {
      return null;
    }
    String repo = repoStr.trim();
    repo = repo.replaceFirst("^https?://(www\\.)?github\\.com/", "");
    while (repo.startsWith("/")) {
      repo = repo.substring(1);
    }
    if (repo.endsWith(".git")) {
      repo = repo.substring(0, repo.length() - 4);
    }
    while (repo.endsWith("/")) {
      repo = repo.substring(0, repo.length() - 1);
    }
    if (repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) {
      return repo;
    }
    return null;
  }

  /**
   * Normalize a path in the repository, empty means the repository root
   *
   * @param pathStr the raw input
   * @return path without leading/trailing slashes and without consecutive slashes
   */
  static String sanitizePath(String pathStr) {
    if (pathStr == null) {
      return "";
    }
    String path = pathStr.trim();
    while (path.startsWith("/")) {
      path = path.substring(1);
    }
    while (path.endsWith("/")) {
      path = path.substring(0, path.length() - 1);
    }
    while (path.contains("//")) {
      path = path.replace("//", "/");
    }
    return path;
  }

  @Override
  public boolean isConfigured() {
    return token != null && repo != null;
  }

  @Override
  public void reset() {
    token = null;
  }

  @NonNull
  @Override
  public Status connect() {
    Status s = Status.OK;
    if (token == null || repo == null) {
      s = Status.NEED_AUTH;
      s.authMethod = AuthMethod.GITHUB;
    }
    return s;
  }

  @Override
  public int getAuthNotice() {
    return org.runnerup.common.R.string.GitHub_auth_notice;
  }

  private static class ApiResponse {
    final int code;
    final String message;
    final JSONObject body;

    ApiResponse(int code, String message, JSONObject body) {
      this.code = code;
      this.message = message;
      this.body = body;
    }
  }

  private ApiResponse api(String method, String path, JSONObject body)
      throws IOException, JSONException {
    HttpURLConnection conn = (HttpURLConnection) new URL(API_URL + path).openConnection();
    conn.setRequestMethod(method);
    conn.setRequestProperty("Authorization", "Bearer " + token);
    conn.setRequestProperty("Accept", "application/vnd.github+json");
    conn.setRequestProperty("X-GitHub-Api-Version", API_VERSION);
    if (body != null) {
      conn.setDoOutput(true);
      conn.setRequestProperty("Content-Type", "application/json");
      try (OutputStream out = conn.getOutputStream()) {
        out.write(body.toString().getBytes(StandardCharsets.UTF_8));
        out.flush();
      }
    }
    int responseCode = conn.getResponseCode();
    String amsg = conn.getResponseMessage();
    JSONObject obj = null;
    try {
      obj = SyncHelper.parse(conn, getName());
    } catch (JSONException e) {
      // Some endpoints may return an empty body
      Log.v(getName(), "No JSON body, code: " + responseCode + ", amsg: " + amsg);
    }
    return new ApiResponse(responseCode, amsg, obj);
  }

  private boolean isOk(ApiResponse rsp) {
    return rsp.code >= HttpURLConnection.HTTP_OK
        && rsp.code < HttpURLConnection.HTTP_MULT_CHOICE;
  }

  /** Branch names must be valid git refs */
  static String sanitizeBranchName(String name) {
    String sanitized = name.replaceAll("[ ~^:?*\\[\\\\]+", "-").replaceAll("\\.\\.", "-");
    while (sanitized.startsWith("/")) {
      sanitized = sanitized.substring(1);
    }
    while (sanitized.endsWith("/")) {
      sanitized = sanitized.substring(0, sanitized.length() - 1);
    }
    while (sanitized.contains("//")) {
      sanitized = sanitized.replace("//", "/");
    }
    if (sanitized.isEmpty() || sanitized.endsWith(".lock") || sanitized.contains("@{")) {
      return null;
    }
    return sanitized;
  }

  private String getDateString() {
    return new SimpleDateFormat(DATE_FORMAT_STRING, Locale.US).format(new Date());
  }

  @NonNull
  @Override
  public Status upload(SQLiteDatabase db, final long mID) {
    Status s = connect();
    if (s != Status.OK) {
      return s;
    }

    Sport sport = Sport.RUNNING;
    long start_time = 0;
    try (Cursor c =
        db.query(
            Constants.DB.ACTIVITY.TABLE,
            new String[] {Constants.DB.ACTIVITY.SPORT, DB.ACTIVITY.START_TIME},
            "_id = " + mID,
            null,
            null,
            null,
            null)) {
      if (c.moveToFirst()) {
        sport = Sport.valueOf(c.getInt(0));
        start_time = c.getLong(1);
      }
    }

    FileFormats format = mFormat;
    if (format == null) {
      format = FileFormats.DEFAULT_FORMATS;
    }
    String fileBase = FileNameHelper.getExportFileNameWithModel(start_time, sport.TapiriikType());
    String directoryPrefix = directory == null || directory.isEmpty() ? "" : directory + "/";
    ArrayList<Pair<String, String>> files = new ArrayList<>();
    try {
      // fileBase ends with '.', e.g. "/RunnerUp_<model>_<date>_<sport>.", and has a leading
      // slash because it is shared with DropBox/WebDAV; build a valid git path from it
      if (format.contains(FileFormats.TCX)) {
        TCX tcx = new TCX(db, ExportOptions.getDefault(), simplifier);
        StringWriter writer = new StringWriter();
        tcx.export(mID, writer);
        files.add(
            new Pair<>(
                sanitizePath(directoryPrefix + fileBase + FileFormats.TCX.getValue()),
                writer.getBuffer().toString()));
      }
      if (format.contains(FileFormats.GPX)) {
        GPX gpx = new GPX(db, ExportOptions.getDefault(), simplifier);
        StringWriter writer = new StringWriter();
        gpx.export(mID, writer);
        files.add(
            new Pair<>(
                sanitizePath(directoryPrefix + fileBase + FileFormats.GPX.getValue()),
                writer.getBuffer().toString()));
      }
      if (files.isEmpty()) {
        Log.e(getName(), "No file format selected for upload");
        return Status.ERROR;
      }
      return pushCommit(files, mID);
    } catch (Exception e) {
      Log.e(getName(), "Error uploading, exception: ", e);
      s = Status.ERROR;
      s.ex = e;
      return s;
    }
  }

  /**
   * Create a commit with the files, using the GitHub Git data API
   *
   * @param files list of path/content pairs
   * @param mID the activity id
   * @return the upload status
   */
  private Status pushCommit(ArrayList<Pair<String, String>> files, final long mID) {
    Status s;
    try {
      String date = getDateString();

      // Resolve target branch and its base commit
      String branch;
      String baseCommit;
      if (newBranch) {
        String candidate = sanitizeBranchName(branchPrefix + date);
        if (candidate == null) {
          Log.e(getName(), "Invalid branch name: " + branchPrefix + date);
          return Status.INCORRECT_USAGE;
        }
        branch = candidate;
        ApiResponse rsp =
            api(RequestMethod.GET.name(), "/repos/" + repo + "/git/ref/heads/" + branch, null);
        if (isOk(rsp) && rsp.body != null) {
          // Branch already exists for this date, add to it
          baseCommit = rsp.body.getJSONObject("object").getString("sha");
        } else if (rsp.code == HttpURLConnection.HTTP_NOT_FOUND) {
          // Create the branch from the default branch
          ApiResponse repoRsp = api(RequestMethod.GET.name(), "/repos/" + repo, null);
          if (!isOk(repoRsp) || repoRsp.body == null) {
            logError(repoRsp, "reading repository");
            return authOrError(repoRsp);
          }
          String defaultBranch = repoRsp.body.getString("default_branch");
          ApiResponse refRsp =
              api(
                  RequestMethod.GET.name(),
                  "/repos/" + repo + "/git/ref/heads/" + defaultBranch,
                  null);
          if (!isOk(refRsp) || refRsp.body == null) {
            logError(refRsp, "reading default branch");
            return authOrError(refRsp);
          }
          baseCommit = refRsp.body.getJSONObject("object").getString("sha");
          ApiResponse createRsp =
              api(
                  RequestMethod.POST.name(),
                  "/repos/" + repo + "/git/refs",
                  new JSONObject()
                      .put("ref", "refs/heads/" + branch)
                      .put("sha", baseCommit));
          if (!isOk(createRsp)) {
            logError(createRsp, "creating branch " + branch);
            return authOrError(createRsp);
          }
        } else {
          logError(rsp, "reading branch " + branch);
          return authOrError(rsp);
        }
      } else {
        ApiResponse repoRsp = api(RequestMethod.GET.name(), "/repos/" + repo, null);
        if (!isOk(repoRsp) || repoRsp.body == null) {
          logError(repoRsp, "reading repository");
          return authOrError(repoRsp);
        }
        branch = repoRsp.body.getString("default_branch");
        ApiResponse refRsp =
            api(RequestMethod.GET.name(), "/repos/" + repo + "/git/ref/heads/" + branch, null);
        if (!isOk(refRsp) || refRsp.body == null) {
          logError(refRsp, "reading default branch");
          return authOrError(refRsp);
        }
        baseCommit = refRsp.body.getJSONObject("object").getString("sha");
      }

      // Base tree of the commit
      ApiResponse commitRsp =
          api(RequestMethod.GET.name(), "/repos/" + repo + "/git/commits/" + baseCommit, null);
      if (!isOk(commitRsp) || commitRsp.body == null) {
        logError(commitRsp, "reading base commit");
        return authOrError(commitRsp);
      }
      String baseTree = commitRsp.body.getJSONObject("tree").getString("sha");

      // Create blobs for the files
      JSONArray tree = new JSONArray();
      for (Pair<String, String> file : files) {
        ApiResponse blobRsp =
            api(
                RequestMethod.POST.name(),
                "/repos/" + repo + "/git/blobs",
                new JSONObject()
                    .put("content", file.second)
                    .put("encoding", "utf-8"));
        if (!isOk(blobRsp) || blobRsp.body == null) {
          logError(blobRsp, "creating blob " + file.first);
          return authOrError(blobRsp);
        }
        tree.put(
            new JSONObject()
                .put("path", file.first)
                .put("mode", "100644")
                .put("type", "blob")
                .put("sha", blobRsp.body.getString("sha")));
      }

      // Create the new tree and commit
      ApiResponse treeRsp =
          api(
              RequestMethod.POST.name(),
              "/repos/" + repo + "/git/trees",
              new JSONObject().put("base_tree", baseTree).put("tree", tree));
      if (!isOk(treeRsp) || treeRsp.body == null) {
        logError(treeRsp, "creating tree");
        return authOrError(treeRsp);
      }
      String commitSha;
      {
        ApiResponse newCommitRsp =
            api(
                RequestMethod.POST.name(),
                "/repos/" + repo + "/git/commits",
                new JSONObject()
                    .put("message", date)
                    .put("tree", treeRsp.body.getString("sha"))
                    .put("parents", new JSONArray().put(baseCommit)));
        if (!isOk(newCommitRsp) || newCommitRsp.body == null) {
          logError(newCommitRsp, "creating commit");
          return authOrError(newCommitRsp);
        }
        commitSha = newCommitRsp.body.getString("sha");
      }

      // Move the branch to the new commit
      ApiResponse refUpdateRsp =
          api(
              RequestMethod.PATCH.name(),
              "/repos/" + repo + "/git/refs/heads/" + branch,
              new JSONObject().put("sha", commitSha).put("force", false));
      if (!isOk(refUpdateRsp)) {
        logError(refUpdateRsp, "updating ref " + branch);
        return authOrError(refUpdateRsp);
      }

      Log.v(getName(), "Committed " + files.size() + " file(s) to " + branch + ": " + commitSha);
      s = Status.OK;
      s.activityId = mID;
      s.externalId = commitSha;
      s.externalIdStatus = ExternalIdStatus.OK;
      return s;

    } catch (IOException | JSONException e) {
      Log.e(getName(), "Error uploading, exception: ", e);
      s = Status.ERROR;
      s.ex = e;
      return s;
    }
  }

  private Status authOrError(ApiResponse rsp) {
    Status s;
    if (rsp.code == HttpURLConnection.HTTP_UNAUTHORIZED
        || rsp.code == HttpURLConnection.HTTP_FORBIDDEN) {
      // token no longer valid
      token = null;
      s = Status.NEED_AUTH;
      s.authMethod = AuthMethod.GITHUB;
    } else {
      s = Status.ERROR;
    }
    return s;
  }

  private void logError(ApiResponse rsp, String what) {
    String error =
        rsp.body != null && rsp.body.has("message") ? noNullStr(rsp.body.optString("message")) : "";
    Log.e(
        getName(),
        "Error " + what + ", code: " + rsp.code + ", amsg: " + rsp.message + " " + error);
  }

  @Override
  public String getActivityUrl(String externalId) {
    if (repo != null && externalId != null) {
      return PUBLIC_URL + "/" + repo + "/commit/" + externalId;
    }
    return null;
  }

  @Override
  public boolean checkSupport(Feature f) {
    switch (f) {
      case UPLOAD:
      case FILE_FORMAT:
        return true;
      default:
        return false;
    }
  }
}
