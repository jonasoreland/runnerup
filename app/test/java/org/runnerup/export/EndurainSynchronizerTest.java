package org.runnerup.export;

/*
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import android.util.Base64;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class EndurainSynchronizerTest {
  private MockedStatic<Base64> base64;

  @Before
  public void setUp() {
    // android.util.Base64 is a stub in local tests; only the base64url flags are delegated
    base64 = mockStatic(Base64.class);
    base64
        .when(
            () ->
                Base64.encodeToString(
                    any(byte[].class), eq(Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING)))
        .thenAnswer(
            i ->
                java.util.Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString((byte[]) i.getArgument(0)));
  }

  @After
  public void tearDown() {
    base64.close();
  }

  @Test
  public void codeChallengeMatchesRfc7636Example() throws Exception {
    assertEquals(
        "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
        EndurainSynchronizer.createCodeChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"));
  }

  @Test
  public void codeVerifierIsRandomAndValid() {
    String verifier = EndurainSynchronizer.createCodeVerifier();

    assertEquals(43, verifier.length());
    assertTrue(verifier.matches("[A-Za-z0-9_-]+"));
    assertNotEquals(verifier, EndurainSynchronizer.createCodeVerifier());
  }
}
