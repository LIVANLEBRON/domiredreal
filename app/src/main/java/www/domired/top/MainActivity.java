package www.domired.top;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "GoogleAuth";
    private WebView myWebView;
    private GoogleSignInClient mGoogleSignInClient;
    private FirebaseAuth mAuth;

    private final ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Log.d(TAG, "Google Sign-In result code: " + result.getResultCode());

                if (result.getResultCode() == RESULT_OK) {
                    Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    try {
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        Log.d(TAG, "Cuenta de Google obtenida: " + account.getEmail());
                        firebaseAuthWithGoogle(account.getIdToken());
                    } catch (ApiException e) {
                        Log.w(TAG, "Falló el Google Sign In - Error code: " + e.getStatusCode(), e);
                        Toast.makeText(MainActivity.this, "Falló el inicio de sesión con Google: " + e.getMessage(),
                                Toast.LENGTH_LONG).show();

                        // Notificar al WebView del error
                        myWebView.post(() -> {
                            myWebView.evaluateJavascript(
                                    "javascript:if(window.androidAuthError){window.androidAuthError('Google Sign-In failed: "
                                            + e.getMessage() + "');}",
                                    null);
                        });
                    }
                } else if (result.getResultCode() == RESULT_CANCELED) {
                    Log.d(TAG, "Usuario canceló el Google Sign-In");
                    Toast.makeText(MainActivity.this, "Inicio de sesión cancelado", Toast.LENGTH_SHORT).show();

                    // Notificar al WebView que el usuario canceló
                    myWebView.post(() -> {
                        myWebView.evaluateJavascript(
                                "javascript:if(window.androidAuthError){window.androidAuthError('User cancelled sign-in');}",
                                null);
                    });
                } else {
                    Log.w(TAG, "Resultado inesperado de Google Sign-In: " + result.getResultCode());
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mAuth = FirebaseAuth.getInstance();

        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();

        mGoogleSignInClient = GoogleSignIn.getClient(this, gso);

        myWebView = (WebView) findViewById(R.id.webview);
        WebSettings webSettings = myWebView.getSettings();
        webSettings.setJavaScriptEnabled(true);
        webSettings.setDomStorageEnabled(true);

        // Habilitar almacenamiento de base de datos para mejor compatibilidad
        webSettings.setDatabaseEnabled(true);

        // Habilitar cookies para mantener sesión
        android.webkit.CookieManager cookieManager = android.webkit.CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(myWebView, true);

        // Permitir contenido mixto (HTTP y HTTPS) si es necesario
        webSettings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        // Mejorar compatibilidad con sitios modernos
        webSettings.setLoadWithOverviewMode(true);
        webSettings.setUseWideViewPort(true);
        webSettings.setSupportZoom(false);

        // Habilitar almacenamiento local y de sesión
        webSettings.setAllowFileAccess(true);
        webSettings.setAllowContentAccess(true);

        myWebView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                // Verificar si hay una sesión existente cuando la página carga
                checkExistingSession();
            }
        });
        myWebView.addJavascriptInterface(new WebAppInterface(), "Android");
        myWebView.loadUrl("https://domired.top/");
    }

    public class WebAppInterface {
        @JavascriptInterface
        public void startGoogleSignIn() {
            Log.d(TAG, "Iniciando Google Sign In desde JavaScript");
            Intent signInIntent = mGoogleSignInClient.getSignInIntent();
            googleSignInLauncher.launch(signInIntent);
        }

        @JavascriptInterface
        public void signOut() {
            Log.d(TAG, "Cerrando sesión desde JavaScript");
            mAuth.signOut();
            mGoogleSignInClient.signOut();
            Toast.makeText(MainActivity.this, "Sesión cerrada", Toast.LENGTH_SHORT).show();
        }

        @JavascriptInterface
        public String getCurrentUser() {
            FirebaseUser user = mAuth.getCurrentUser();
            if (user != null) {
                return "{\"name\":\"" + user.getDisplayName() + "\",\"email\":\"" + user.getEmail() + "\",\"uid\":\""
                        + user.getUid() + "\"}";
            }
            return null;
        }
    }

    private void checkExistingSession() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            Log.d(TAG, "Usuario ya autenticado: " + user.getDisplayName());
            // Obtener el token antes de notificar al WebView
            user.getIdToken(false).addOnCompleteListener(tokenTask -> {
                if (tokenTask.isSuccessful()) {
                    String idToken = tokenTask.getResult().getToken();
                    notifyWebOfAuthState(user, idToken);
                } else {
                    notifyWebOfAuthState(user, "");
                }
            });
        } else {
            Log.d(TAG, "No hay usuario autenticado");
        }
    }

    private void notifyWebOfAuthState(FirebaseUser user, String idToken) {
        if (user != null) {
            // Incluir el idToken para que el WebView pueda autenticarse con Firebase
            String userJson = "{\"name\":\"" + user.getDisplayName() + "\",\"email\":\"" + user.getEmail()
                    + "\",\"uid\":\"" + user.getUid() + "\",\"idToken\":\"" + idToken + "\"}";
            String jsCode = "javascript:if(window.androidAuthSuccess){window.androidAuthSuccess(" + userJson
                    + ");} else if(window.androidRefreshSession){window.androidRefreshSession();}";

            myWebView.post(() -> {
                myWebView.evaluateJavascript(jsCode, result -> {
                    Log.d(TAG, "Notificación de autenticación enviada al web: " + result);
                });
            });
        }
    }

    private void firebaseAuthWithGoogle(String googleIdToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(googleIdToken, null);
        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        Log.d(TAG, "Autenticación nativa exitosa.");
                        FirebaseUser user = mAuth.getCurrentUser();
                        Toast.makeText(MainActivity.this, "¡Bienvenido, " + user.getDisplayName() + "!",
                                Toast.LENGTH_LONG).show();

                        // Pasar el Google ID Token ORIGINAL al WebView (no el Firebase ID Token)
                        // El WebView usará este token de Google para autenticarse directamente
                        Log.d(TAG, "Enviando Google ID Token al WebView");
                        notifyWebOfAuthState(user, googleIdToken);

                    } else {
                        Log.w(TAG, "Falló la autenticación con Firebase", task.getException());
                        Toast.makeText(MainActivity.this, "Falló la autenticación con Firebase.", Toast.LENGTH_SHORT)
                                .show();

                        // Notificar al web del error
                        myWebView.post(() -> {
                            myWebView.evaluateJavascript(
                                    "javascript:if(window.androidAuthError){window.androidAuthError('Authentication failed');}",
                                    null);
                        });
                    }
                });
    }

    @Override
    public void onBackPressed() {
        // Si el WebView puede retroceder, hacerlo
        if (myWebView.canGoBack()) {
            myWebView.goBack();
        } else {
            // Si no, comportamiento normal (salir de la app)
            super.onBackPressed();
        }
    }
}