package com.fedex.be.dom;

import java.io.StringReader;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.xml.sax.InputSource;

import com.tibco.cep.runtime.model.element.Concept;
import com.tibco.cep.runtime.model.element.Property;
import com.tibco.cep.runtime.model.element.PropertyArrayConcept;
import com.tibco.cep.runtime.model.element.PropertyAtom;
import com.tibco.cep.runtime.model.element.PropertyAtomConcept;
import com.tibco.cep.runtime.model.event.SimpleEvent;
import com.tibco.cep.runtime.session.RuleSession;
import com.tibco.cep.runtime.session.RuleSessionManager;

@com.tibco.be.model.functions.BEPackage(
	catalog = "TIB",
	category = "DOM",
	synopsis = "Convert DOM data between different formats; and assert/delete DOM-generated concepts"
)
public class DOMDataHelper {
	static SAXParserFactory saxFactory = null;

	@com.tibco.be.model.functions.BEFunction(
		name = "serializeToJSON",
		signature = "String serializeToJSON(Concept concept, boolean pretty)",
		params = {
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="concept", type="Concept", desc="Concept instance to be serialized."),
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="pretty", type="boolean", desc="If true, return JSON with indendation for better readability.")
		},
		freturn = @com.tibco.be.model.functions.FunctionParamDescriptor(name="", type="String", desc="JSON data of the concept."),
		version = "1.0",
		see = "",
		mapper = @com.tibco.be.model.functions.BEMapper(),
		description = "Serialize concept into JSON.",
		cautions = "none",
		fndomain = {com.tibco.be.model.functions.FunctionDomain.ACTION},
		example = "")
	public static String serializeToJSON(Object concept, boolean pretty) {
		if (null == concept) {
			return null;
		}
		try {
			return (new JSONHelper()).serializeToJSON((Concept) concept, pretty);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Failed to serialize object of type " + concept.getClass().getName(), e);
		}
	}

	@com.tibco.be.model.functions.BEFunction(
		name = "createInstaceFromJSON",
		signature = "Concept createInstaceFromJSON(String uri, String json, boolean isTransient)",
		params = {
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="uri", type="String", desc="URI of the mapped concept"),
		    @com.tibco.be.model.functions.FunctionParamDescriptor(name="json", type="String", desc="JSON data used to create the concept."),
		    @com.tibco.be.model.functions.FunctionParamDescriptor(name="isTransient", type="boolean", desc="If false, the returned concept will be asserted into working memory.")
		},
		freturn = @com.tibco.be.model.functions.FunctionParamDescriptor(name="", type="Object", desc="The concept created from the JSON string. A concept property is mapped only if the property name matches a JSON token."),
		version = "1.0",
		see = "",
		mapper = @com.tibco.be.model.functions.BEMapper(),
		description = "Map JSON to a concept of specified URI. Return the new concept instance",
		cautions = "none",
		fndomain = {com.tibco.be.model.functions.FunctionDomain.ACTION},
		example = "")
	public static Object createInstaceFromJSON(String uri, String json, boolean isTransient) {
		if (null == uri || null == json || uri.isEmpty() || json.isEmpty()) {
			return null;
		}
		try {
			Concept obj = (new JSONHelper().deserializeToConcept(uri, json));
			if (obj != null && !isTransient) {
				assertObject(obj, false);
			}
			return obj;
		} catch (Throwable err) {
			err.printStackTrace();
			throw new RuntimeException("Failed to create instance of type " + uri, err);
		}
	}

	@com.tibco.be.model.functions.BEFunction(
		name = "serializeToXML",
		signature = "String serializeToXML(Concept concept, String namespace, boolean pretty)",
		params = {
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="concept", type="Concept", desc="Concept instance to be serialized."),
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="namespace", type="String", desc="Namespace of the resulting XML, or null if use concept default namespace."),
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="pretty", type="boolean", desc="If true, return XML with indendation for better readability.")
		},
		freturn = @com.tibco.be.model.functions.FunctionParamDescriptor(name="", type="String", desc="XML data of the concept."),
		version = "1.0",
		see = "",
		mapper = @com.tibco.be.model.functions.BEMapper(),
		description = "Serialize concept into XML using specified namespace. If namespace is specified, return XML without concept type info; otherwise, return XML using BE concept namespace and keep concept type info.",
		cautions = "none",
		fndomain = {com.tibco.be.model.functions.FunctionDomain.ACTION},
		example = "")
	public static String serializeToXML(Object concept, String namespace, boolean pretty) {
		if (null == concept) {
			return null;
		}
		try {
			return (new ConceptSerializer()).serializeToXML((Concept) concept, namespace, pretty);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Failed to serialize object of type " + concept.getClass().getName(), e);
		}
	}
	
	@com.tibco.be.model.functions.BEFunction(
		name = "createConceptSerializer",
		signature = "Object createConceptSerializer(String rootname, String namespace)",
		params = {
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="rootname", type="String", desc="Name of the XML root element."),
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="namespace", type="String", desc="Namespace of the resulting XML node.")
		},
		freturn = @com.tibco.be.model.functions.FunctionParamDescriptor(name="", type="Object", desc="The concept serializer object"),
		version = "1.0",
		see = "",
		mapper = @com.tibco.be.model.functions.BEMapper(),
		description = "Create a concept serializer with a specified root name and namespace.",
		cautions = "none",
		fndomain = {com.tibco.be.model.functions.FunctionDomain.ACTION},
		example = "")
	public static Object createConceptSerializer(String rootname, String namespace) {
		try {
			ConceptSerializer serializer = new ConceptSerializer();
			serializer.createRootNode(rootname, namespace);
			return serializer;
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Failed to create XML root " + rootname, e);
		}
	}		

	@com.tibco.be.model.functions.BEFunction(
		name = "addConceptToXML",
		signature = "void addConceptToXML(Object serializer, Concept concept, String namespace)",
		params = {
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="serializer", type="Object", desc="The XML serializer returned by createConceptSerializer."),
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="concept", type="Concept", desc="Concept instance to be serialized."),
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="namespace", type="String", desc="Namespace of the resulting XML, or null if use concept default namespace.")
		},
		freturn = @com.tibco.be.model.functions.FunctionParamDescriptor(name="", type="void", desc=""),
		version = "1.0",
		see = "",
		mapper = @com.tibco.be.model.functions.BEMapper(),
		description = "Convert concept into XML node using specified namespace. Append the result to an XML serializer.",
		cautions = "none",
		fndomain = {com.tibco.be.model.functions.FunctionDomain.ACTION},
		example = "")
	public static void addConceptToXML(Object serializer, Object concept,
			String namespace) {
		if (null == concept || null == serializer) {
			return;
		}
		try {
			ConceptSerializer cs = (ConceptSerializer) serializer;
			cs.addConcept((Concept) concept, namespace);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Failed to append concept "
					+ concept.getClass().getName(), e);
		}
	}
	
	@com.tibco.be.model.functions.BEFunction(
		name = "formatXML",
		signature = "String formatXML(Object serializer, boolean pretty)",
		params = {
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="serializer", type="Object", desc="The XML serializer returned by createConceptSerializer."),
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="pretty", type="boolean", desc="If true, return XML with indendation for better readability.")
		},
		freturn = @com.tibco.be.model.functions.FunctionParamDescriptor(name="", type="String", desc="The formated XML string with content of the serializer."),
		version = "1.0",
		see = "",
		mapper = @com.tibco.be.model.functions.BEMapper(),
		description = "Return formated XML string of the content in a XML serializer.",
		cautions = "none",
		fndomain = {com.tibco.be.model.functions.FunctionDomain.ACTION},
		example = "")
	public static String formatXML(Object serializer, boolean pretty) {
		if (null == serializer) {
			return "";
		}
		try {
			ConceptSerializer cs = (ConceptSerializer) serializer;
			return cs.toXMLString(pretty);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Failed transform XML", e);
		}
	}		

	@com.tibco.be.model.functions.BEFunction(
	    name = "createInstaceFromXML",
	    signature = "Concept createInstaceFromXML(String uri, String xml, boolean isTransient)",
	    params = {
	    	@com.tibco.be.model.functions.FunctionParamDescriptor(name="uri", type="String", desc="URI of the mapped concept"),
	    	@com.tibco.be.model.functions.FunctionParamDescriptor(name="xml", type="String", desc="XML data used to create the concept."),
	    	@com.tibco.be.model.functions.FunctionParamDescriptor(name="isTransient", type="boolean", desc="If false, the returned concept will be asserted into working memory.")
	    },
	    freturn = @com.tibco.be.model.functions.FunctionParamDescriptor(name="", type="Object", desc="The concept created from the XML. A concept property is mapped only if the property name matches an XML element."),
	    version = "1.0",
	    see = "",
	    mapper = @com.tibco.be.model.functions.BEMapper(),
	    description = "Map XML to a concept of specified URI. Return the new concept instance",
	    cautions = "none",
	    fndomain = {com.tibco.be.model.functions.FunctionDomain.ACTION},
	    example = "")
	public static Object createInstaceFromXML(String uri, String xml, boolean isTransient) {
		if (null == uri || null == xml || uri.isEmpty() || xml.isEmpty()) {
			return null;
		}
		if (null == saxFactory) {
			saxFactory = SAXParserFactory.newInstance();
			saxFactory.setNamespaceAware(true);
		}
		StringReader xmlReader = new StringReader(xml);
		try {
			SAXParser saxParser = saxFactory.newSAXParser();
			RuleSession session = RuleSessionManager.getCurrentRuleSession();
			SaxHandler handler = new SaxHandler(session);
			handler.setRootUri(uri);
			saxParser.parse(new InputSource(xmlReader), handler);
			Concept obj = handler.root();
			if (obj != null && !isTransient) {
				assertObject(obj, false);
			}
			return obj;
		} catch (Throwable err) {
			err.printStackTrace();
			throw new RuntimeException("Failed to create instance from XML for type " + uri, err);
		} finally {
			if (xmlReader != null) {
				xmlReader.close();
			}
		}
	}

	@com.tibco.be.model.functions.BEFunction(
		name = "createInstaceFromEvent",
		signature = "Concept createInstaceFromEvent(String uri, Object event, boolean isTransient)",
		params = {
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="uri", type="String", desc="URI of the mapped concept"),
		    @com.tibco.be.model.functions.FunctionParamDescriptor(name="event", type="SimpleEvent", desc="Event that contains XML payload used to create concept."),
		    @com.tibco.be.model.functions.FunctionParamDescriptor(name="isTransient", type="boolean", desc="If false, the returned concept will be asserted into working memory.")
		},
		freturn = @com.tibco.be.model.functions.FunctionParamDescriptor(name="", type="Object", desc="The concept created from the XML payload of the event. A concept property is mapped only if the property name matches an XML element."),
		version = "1.0",
		see = "",
		mapper = @com.tibco.be.model.functions.BEMapper(),
		description = "Map XML payload of an event to a concept of specified URI. Return the new concept instance",
		cautions = "none",
		fndomain = {com.tibco.be.model.functions.FunctionDomain.ACTION},
		example = "")
	public static Object createInstaceFromEvent(String uri, Object event,
			boolean isTransient) {
		if (null == uri || uri.isEmpty()) {
			return null;
		}
		SimpleEvent evt = null;
		if (event instanceof com.tibco.cep.runtime.model.event.SimpleEvent) {
			evt = (SimpleEvent) event;
			if (null == evt.getPayload()) {
				return null;
			}
		} else {
			return null;
		}

		try {
			RuleSession session = RuleSessionManager.getCurrentRuleSession();
			EventHandler handler = new EventHandler(session);
			Object cons = handler.createConceptFromEvent(uri, evt);
			if (cons != null && !isTransient) {
				assertObject(cons, false);
			}
			return cons;
		} catch (Throwable err) {
			err.printStackTrace();
			throw new RuntimeException("Failed to create instance from event for type "
					+ uri, err);
		}
	}
	
	@com.tibco.be.model.functions.BEFunction(
		name = "assertObject",
		signature = "void assertObject(Concept concept, boolean includeReferenced)",
		params = {
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="concept", type="Concent", desc="Concept instance to be asserted"),
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="includeReferenced", type="boolean", desc="If true, assert all its referenced concepts too.")
		},
		freturn = @com.tibco.be.model.functions.FunctionParamDescriptor(name="", type="void"),
		version = "1.0",
		see = "",
		mapper = @com.tibco.be.model.functions.BEMapper(),
		description = "Assert a concept, and optionally its referenced concepts, into working memory.",
		cautions = "none",
		fndomain = {com.tibco.be.model.functions.FunctionDomain.ACTION},
		example = "")
	public static void assertObject(Object concept, boolean includeReferenced) {
		if (concept != null) {
			Concept cons = (Concept) concept;
			try {
				assertConcept(RuleSessionManager.getCurrentRuleSession(), cons, includeReferenced);
			} catch (Exception e) {
				String msg = String.format("Failed to assert object: type=%s extId=%s", cons.getType(), cons.getExtId());
				e.printStackTrace();
				throw new RuntimeException(msg, e);
			}
		}
	}
	
	private static void assertConcept(RuleSession session, Concept cons, boolean includeReferenced) throws Exception {
		if (null == cons || null == session) {
			return;
		}
		session.assertObject(cons, true);
		if (!includeReferenced) {
			return;
		}
		for (Property prop : cons.getProperties()) {
			if (prop instanceof Property.PropertyConceptReference) {
				if (prop instanceof PropertyArrayConcept) {
					PropertyAtom[] refs = ((PropertyArrayConcept) prop).toArray();
					if (refs != null) {
						for (PropertyAtom item : refs) {
							Concept ref = ((PropertyAtomConcept) item).getConcept();
							assertConcept(session, ref, includeReferenced);
						}
					}
				} else {
					Concept ref = ((PropertyAtomConcept) prop).getConcept();
					assertConcept(session, ref, includeReferenced);
				}
			}
		}
	}

	@com.tibco.be.model.functions.BEFunction(
		name = "deleteObject",
		signature = "void deleteObject(Concept concept, boolean includeReferenced)",
		params = {
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="concept", type="Concent", desc="Concept instance to be deleted"),
			@com.tibco.be.model.functions.FunctionParamDescriptor(name="includeReferenced", type="boolean", desc="If true, delete all its referenced concepts too.")
		},
		freturn = @com.tibco.be.model.functions.FunctionParamDescriptor(name="", type="void"),
		version = "1.0",
		see = "",
		mapper = @com.tibco.be.model.functions.BEMapper(),
		description = "Delete a concept, and optionally its referenced concepts, from working memory and cache.",
		cautions = "none",
		fndomain = {com.tibco.be.model.functions.FunctionDomain.ACTION},
		example = "")
	public static void deleteObject(Object concept, boolean includeReferenced) {
		if (concept != null) {
			Concept cons = (Concept) concept;
			try {
				deleteConcept(RuleSessionManager.getCurrentRuleSession(), cons, includeReferenced);
			} catch (Exception e) {
				String msg = String.format("Failed to delete object: type=%s extId=%s", cons.getType(),
						cons.getExtId());
				e.printStackTrace();
				throw new RuntimeException(msg, e);
			}
		}
	}

	private static void deleteConcept(RuleSession session, Concept cons, boolean includeReferenced) throws Exception {
		if (null == cons || null == session) {
			return;
		}
		session.retractObject(cons, true);
		if (!includeReferenced) {
			return;
		}
		for (Property prop : cons.getProperties()) {
			if (prop instanceof Property.PropertyConceptReference) {
				if (prop instanceof PropertyArrayConcept) {
					PropertyAtom[] refs = ((PropertyArrayConcept) prop).toArray();
					if (refs != null) {
						for (PropertyAtom item : refs) {
							Concept ref = ((PropertyAtomConcept) item).getConcept();
							deleteConcept(session, ref, includeReferenced);
						}
					}
				} else {
					Concept ref = ((PropertyAtomConcept) prop).getConcept();
					deleteConcept(session, ref, includeReferenced);
				}
			}
		}
	}
}
