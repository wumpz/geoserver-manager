/*
 *  GeoServer-Manager - Simple Manager Library for GeoServer
 *  
 *  Copyright (C) 2007,2011 GeoSolutions S.A.S.
 *  http://www.geo-solutions.it
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 * 
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 * 
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package it.geosolutions.geoserver.rest;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.sf.json.JSON;
import net.sf.json.JSONSerializer;
import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.Credentials;
import org.apache.hc.client5.http.auth.UsernamePasswordCredentials;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.client5.http.classic.methods.HttpDelete;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.classic.methods.HttpPut;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.entity.mime.HttpMultipartMode;
import org.apache.hc.client5.http.entity.mime.MultipartEntityBuilder;
import org.apache.hc.client5.http.impl.DefaultHttpRequestRetryStrategy;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.http.io.entity.AbstractHttpEntity;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.FileEntity;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;

/**
 * Low level HTTP utilities.
 */
public class HTTPUtils {

  private static final Logger LOG = Logger.getLogger(HTTPUtils.class.getName());

  /**
   * Performs an HTTP GET on the given URL.
   *
   * @param url The URL where to connect to.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   */
  public static String get(String url) throws MalformedURLException {
    return get(url, null, null);
  }
	
	private static final PoolingHttpClientConnectionManager conPool = PoolingHttpClientConnectionManagerBuilder.create()
			.setMaxConnTotal(5)
			.setMaxConnPerRoute(2)
			.build();

  /**
   * Performs an HTTP GET on the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   */
  public static String get(String url, String username, String pw) {
		HttpClient client = buildHttpClient(username, pw);
		HttpGet httpMethod = new HttpGet(url);
		try {
			return client.execute(httpMethod, response -> {
				int status = response.getCode();
				if (status == HttpStatus.SC_OK ) {
						HttpEntity entity = response.getEntity();
						String data = EntityUtils.toString(entity);
						if (data.trim().length() > 0) { 
							return data;
						} else {
							LOG.warning("ResponseBody is empty");
						}
				}
				return null;
			});
		} catch (IOException ex) {
			LOG.log(Level.SEVERE, null, ex);
			return null;
		}
  }

	private static HttpClient buildHttpClient(String username, String pw) {
		RequestConfig requestConfig = RequestConfig.custom()
						.setConnectTimeout(Timeout.ofSeconds(30))
						.setConnectionRequestTimeout(Timeout.ofSeconds(30))
						.setResponseTimeout(Timeout.ofSeconds(120))
						.build();
		
	var builder = HttpClientBuilder.create();
	if ( username!= null ) {
		BasicCredentialsProvider provider = new BasicCredentialsProvider();
		UsernamePasswordCredentials credentials = new UsernamePasswordCredentials(username, pw != null ? pw.toCharArray() : new char[0]);
		provider.setCredentials(new AuthScope(null, -1), credentials);
		builder.setDefaultCredentialsProvider(provider);
	}
	return builder.setDefaultRequestConfig(requestConfig).setRetryStrategy(new DefaultHttpRequestRetryStrategy(3, TimeValue.ofSeconds(1))).setConnectionManager(conPool)
						.useSystemProperties()
						.build();
	}

  /**
   * Executes a request using the GET method and parses the result as a json object.
   *
   * @param path The path to request.
   *
   * @return The result parsed as json.
   */
  public static JSON getAsJSON(String url, String username, String pw) throws Exception {
    String response = get(url, username, pw);
    return json(response);
  }

  public static JSON json(String content) {
    return JSONSerializer.toJSON(content);
  }

  /**
   * PUTs a File to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param file The File to be sent.
   * @param contentType The content-type to advert in the PUT.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String put(String url, File file, String contentType, String username, String pw) {
    return put(url, new FileEntity(file, ContentType.parse(contentType)), username, pw);
  }

  /**
   * PUTs a String to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param content The content to be sent as a String.
   * @param contentType The content-type to advert in the PUT.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String put(String url, String content, String contentType, String username, String pw) {
    return put(url, new StringEntity(content, ContentType.parse(contentType)), username, pw);
  }

  /**
   * PUTs a String representing an XML document to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param content The XML content to be sent as a String.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String putXml(String url, String content, String username, String pw) {
    return put(url, content, "text/xml", username, pw);
  }

  /**
   * PUTs a String representing an JSON Object to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param content The JSON Object to be sent as a String.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String putJson(String url, String content, String username, String pw) {
    return put(url, content, "application/json", username, pw);
  }

  /**
   * Performs a PUT to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param requestEntity The request to be sent.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String put(String url, AbstractHttpEntity requestEntity, String username, String pw) {
    return send(new HttpPut(url), url, requestEntity, username, pw);
  }

  /**
   * POSTs a File to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param file The File to be sent.
   * @param contentType The content-type to advert in the POST.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String post(String url, File file, String contentType, String username, String pw) {
    return post(url, new FileEntity(file, ContentType.parse(contentType)), username, pw);
  }

  /**
   * POSTs a String to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param content The content to be sent as a String.
   * @param contentType The content-type to advert in the POST.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String post(String url, String content, String contentType, String username, String pw) {
    return post(url, new StringEntity(content, ContentType.parse(contentType)), username, pw);
  }

  /**
   * POSTs a list of files as attachments to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param dir The folder containing the attachments.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String postMultipartForm(String url, File dir, String username, String pw) {
    try {
      File[] files = dir.listFiles(File::isFile);
      if (files == null) {
        LOG.severe("Cannot read directory " + dir + " -- POST " + url + " aborted");
        return null;
      }
			
			MultipartEntityBuilder builder = MultipartEntityBuilder.create()
          .setMode(HttpMultipartMode.EXTENDED);
			
			for (File f : files) {
        builder.addBinaryBody(f.getName(), f, ContentType.APPLICATION_OCTET_STREAM, f.getName());
      }
      HttpEntity multipart = builder.build();
			
      return post(url, multipart, username, pw);
    } catch (Exception ex) {
      LOG.log(Level.SEVERE, "Cannot POST " + url, ex);
      return null;
    }
  }

  /**
   * POSTs a String representing an XML document to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param content The XML content to be sent as a String.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String postXml(String url, String content, String username, String pw) {
    return post(url, content, "text/xml", username, pw);
  }

  /**
   * POSTs a String representing an JSON Object to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param content The JSON content to be sent as a String.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String postJson(String url, String content, String username, String pw) {
    return post(url, content, "application/json", username, pw);
  }

  /**
   * Performs a POST to the given URL. <BR>
   * Basic auth is used if both username and pw are not null.
   *
   * @param url The URL where to connect to.
   * @param requestEntity The request to be sent.
   * @param username Basic auth credential. No basic auth if null.
   * @param pw Basic auth credential. No basic auth if null.
   * @return The HTTP response as a String if the HTTP response code was 200 (OK).
   * @throws MalformedURLException
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  public static String post(String url, HttpEntity requestEntity, String username, String pw) {
    return send(new HttpPost(url), url, requestEntity, username, pw);
  }

  /**
   * Send an HTTP request (PUT or POST) to a server. <BR>
   * Basic auth is used if both username and pw are not null.
   * <P>
   * Only
   * <UL>
   * <LI>200: OK</LI>
   * <LI>201: ACCEPTED</LI>
   * <LI>202: CREATED</LI>
   * </UL>
   * are accepted as successful codes; in these cases the response string will be returned.
   *
   * @return the HTTP response or <TT>null</TT> on errors.
   */
  private static String send(final HttpUriRequestBase httpMethod, String url,
          HttpEntity requestEntity, String username, String pw) {
    HttpClient client = buildHttpClient(username, pw);
    try {
      if (requestEntity != null) {
        httpMethod.setEntity(requestEntity);
      }
      return client.execute(httpMethod, response -> {
				int status = response.getCode();
				switch (status) {
        case HttpURLConnection.HTTP_OK:
        case HttpURLConnection.HTTP_CREATED:
        case HttpURLConnection.HTTP_ACCEPTED:
          return EntityUtils.toString(response.getEntity());
        default:
          String responseBody = EntityUtils.toString(response.getEntity());
          LOG.warning("Bad response: code[" + status + "]" + " msg[" + response.getReasonPhrase() + "]"
                  + " url[" + url + "]" + " method[" + httpMethod.getClass().getSimpleName()
                  + "]: " + (responseBody != null ? responseBody : ""));
          return null;
      }
			});
    } catch (ConnectException e) {
      LOG.info("Couldn't connect to [" + url + "]");
      return null;
    } catch (IOException e) {
      LOG.severe("Error talking to " + url + " : " + e.getLocalizedMessage());
      return null;
    } 
  }

  public static boolean delete(String url, final String user, final String pw) {
    HttpClient client = buildHttpClient(user, pw);
    try {
      HttpDelete httpMethod = new HttpDelete(url);
      return  client.execute(httpMethod, response -> {
				return response.getCode() == HttpStatus.SC_OK;
			});
    } catch (ConnectException e) {
      LOG.info("Couldn't connect to [" + url + "]");
    } catch (IOException e) {
      LOG.log(Level.WARNING, "Error talking to [" + url + "]", e);
    } 
    return false;
  }

  /**
   * @return true if the server response was an HTTP_OK
   */
  public static boolean httpPing(String url) {
    return httpPing(url, null, null);
  }

  public static boolean httpPing(String url, String username, String pw) {
    HttpClient client = buildHttpClient(username, pw);
		HttpGet httpMethod = new HttpGet(url);
		try {
			return client.execute(httpMethod, response -> response.getCode() == HttpStatus.SC_OK);
		} catch (IOException ex) {
			LOG.log(Level.SEVERE, null, ex);
			return false;
		}
  }

  /**
   * Used to query for REST resources.
   *
   * @param url The URL of the REST resource to query about.
   * @param username
   * @param pw
   * @return true on 200, false on 404.
   * @throws RuntimeException on unhandled status or exceptions.
   */
  public static boolean exists(String url, String username, String pw) {
		HttpClient client = buildHttpClient(username, pw);
		HttpGet httpMethod = new HttpGet(url);
		try {
			return client.execute(httpMethod, response -> { 
				return switch (response.getCode()) {
					case HttpStatus.SC_OK -> true;
					case HttpStatus.SC_NOT_FOUND -> false;
					default ->
						throw new RuntimeException("Unhandled response status at '" + url + "': (" + response.getCode() + ") ");
			};});
		} catch (IOException ex) {
			LOG.log(Level.SEVERE, null, ex);
			return false;
		}
  }

  /**
   * @param geoserverURL
   * @return recursively remove ending slashes
   */
  public static String decurtSlash(String geoserverURL) {
    if (geoserverURL != null && geoserverURL.endsWith("/")) {
      geoserverURL = decurtSlash(geoserverURL.substring(0, geoserverURL.length() - 1));
    }
    return geoserverURL;
  }

  /**
   * @param str a string array
   * @return create a StringBuilder appending all the passed arguments
   */
  public static StringBuilder append(String... str) {
    if (str == null) {
      return null;
    }

    StringBuilder buf = new StringBuilder();
    for (String s : str) {
      if (s != null) {
        buf.append(s);
      }
    }
    return buf;
  }

  /**
   * Wrapper for {@link #append(String...)}
   *
   * @param base base URL
   * @param str strings to append
   * @return the base URL with parameters attached
   */
  public static StringBuilder append(URL base, String... str) {
    if (str == null) {
      return append(base.toString());
    }

    StringBuilder buf = new StringBuilder(base.toString());
    for (String s : str) {
      if (s != null) {
        buf.append(s);
      }
    }
    return buf;
  }

}
