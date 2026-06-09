package com.fedex.be.dom;
import java.io.StringWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.Calendar;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import com.tibco.cep.kernel.service.logging.Level;
import com.tibco.cep.kernel.service.logging.LogManagerFactory;
import com.tibco.cep.kernel.service.logging.Logger;
import com.tibco.cep.runtime.model.element.Concept;
import com.tibco.cep.runtime.model.element.Property;
import com.tibco.cep.runtime.model.element.PropertyArray;
import com.tibco.cep.runtime.model.element.PropertyAtom;
import com.tibco.cep.runtime.model.element.PropertyAtomBoolean;
import com.tibco.cep.runtime.model.element.PropertyAtomConcept;
import com.tibco.cep.runtime.model.element.PropertyAtomDateTime;
import com.tibco.cep.runtime.model.element.PropertyAtomDouble;
import com.tibco.cep.runtime.model.element.PropertyAtomInt;
import com.tibco.cep.runtime.model.element.PropertyAtomLong;
import com.tibco.cep.runtime.model.element.PropertyAtomString;
import com.tibco.xml.data.primitive.ExpandedName;

public class ConceptSerializer {
    private static final Logger LOGGER = LogManagerFactory.getLogManager().getLogger(ConceptSerializer.class);
    
	private DocumentBuilder builder;
	private Transformer xformer;
	private String ns = null;
	private Document doc = null;
	private boolean useConceptDefault = false;

	public ConceptSerializer() throws ParserConfigurationException,
			TransformerConfigurationException {
		DocumentBuilderFactory domFactory = DocumentBuilderFactory
				.newInstance();
		domFactory.setNamespaceAware(true);
		builder = domFactory.newDocumentBuilder();
		TransformerFactory tf = TransformerFactory.newInstance();
		try {
			tf.setAttribute("indent-number", new Integer(3));
		} catch (Exception e) {
            LOGGER.log(Level.INFO, "Cannot set indent-number for pretty XML; Old xlan lib may have been loaded while running JDK 1.8.");
		}
		xformer = tf.newTransformer();
	}
	
	/**
	 * Serialize concept into XML using specified namespace. If namespace is specified, return XML without concept type info,
	 * otherwise, return XML using BE concept namespace and keep concept type info.
	 * 
	 * @param cons the concept to be serialized
	 * @param ns the namespace of the returned XML, or null if using default Concept namespace
	 * @param pretty true to return XML with readable indentations
	 * @return serialized XML
	 */
	public String serializeToXML(Concept cons, String ns, boolean pretty) throws Exception {
		ExpandedName eName = cons.getExpandedName();
		setNamespace(eName, ns);
		Node root = createDocument(eName.getLocalName());
		serializeConcept(cons, root);
		return toXMLString(pretty);
	}
	
	private void setNamespace(ExpandedName eName, String ns) throws Exception {
		if (null == ns) {
			this.ns = eName.getNamespaceURI();
			this.useConceptDefault = true;
		} else {
			this.ns = ns;
			this.useConceptDefault = false;
		}
	}
	
	/**
	 * Create empty XML root element.
	 * @param rootName name of the root element
	 * @param ns namespace of the returned XML node
	 * @return resulting empty XML root element
	 * @throws Exception
	 */
	public Node createRootNode(String rootName, String ns) throws Exception {
		this.ns = ns;
		this.useConceptDefault = false;
		return createDocument(rootName);
	}

	/**
	 * Convert a BE concept to XML DOM tree using lower-camel-case root-name, and append the result as a child of this doc's root.
	 * @param cons the BE concept to be appended
	 * @param ns namespace used to convert concept to XML, or null if using default concept namespace
	 * @throws Exception
	 */
	public void addConcept(Concept cons, String ns) throws Exception {
		String rootNS = this.ns; // save the root doc namespace

		ExpandedName eName = cons.getExpandedName();
		setNamespace(eName, ns);
		// use lower-camel-case for embedded concepts
		String consName = eName.getLocalName();
		consName = String.valueOf(Character.toLowerCase(consName.charAt(0))) + consName.substring(1, consName.length());
		Node consRoot = createChildElement(this.doc.getDocumentElement(), consName, null);
		serializeConcept(cons, consRoot);
		
		this.ns = rootNS;  // set original namespace
	}

	private void serializeConcept(Concept cons, Node node) {
		if (null == cons) {
			return;
		}
		org.w3c.dom.Element elem = (org.w3c.dom.Element) node;
		if (this.useConceptDefault) {
			elem.setAttribute("Id", String.valueOf(cons.getId()));
			elem.setAttribute("type", cons.getExpandedName().getNamespaceURI());
		}
		String extId = cons.getExtId();
		if (extId != null && !extId.isEmpty()) {
			elem.setAttribute("extId", extId);
		}
		for (Property prop : cons.getProperties()) {
			serializeProperty(prop, node);
		}
	}
	
	private void serializeProperty(Property prop, Node node) {
		String name = prop.getName();
		if (prop instanceof PropertyAtomLong) {
			createChildElement(node, name, String.valueOf(((PropertyAtomLong) prop).getLong()));
		} else if (prop instanceof PropertyAtomInt) {
			createChildElement(node, name, String.valueOf(((PropertyAtomInt) prop).getInt()));
		} else if (prop instanceof PropertyAtomDouble) {
			createChildElement(node, name, String.valueOf(((PropertyAtomDouble) prop).getDouble()));
		} else if (prop instanceof PropertyAtomBoolean) {
			createChildElement(node, name, String.valueOf(((PropertyAtomBoolean) prop).getBoolean()));
		} else if (prop instanceof PropertyAtomString) {
			String text = ((PropertyAtomString) prop).getString();
			if (text != null && !text.isEmpty()) {
				createChildElement(node, name, text);
			}
		} else if (prop instanceof PropertyAtomDateTime) {
			Calendar cal = ((PropertyAtomDateTime) prop).getDateTime();
			if (cal != null) {
				int millis = cal.get(Calendar.MILLISECOND);
				String fmtStr = dateOrTimeFormat(name, millis);
				SimpleDateFormat df = new SimpleDateFormat(fmtStr);
				df.setTimeZone(cal.getTimeZone());
				createChildElement(node, name, df.format(cal.getTime()));
			}
		} else if (prop instanceof PropertyAtomConcept) {
			Concept obj = ((PropertyAtomConcept) prop).getConcept();
			if (obj != null) {
				Node child = createChildElement(node, name, null);
				serializeConcept(obj, child);
			}
		} else if (prop instanceof PropertyArray) {
			for (PropertyAtom pa : ((PropertyArray) prop).toArray()) {
				serializeProperty(pa, node);
			}
		} else {
            LOGGER.log(Level.INFO, "Cannot process property %s of type %s", prop.getName(), prop.getClass().getName());
		}
	}
	
	private String dateOrTimeFormat(String name, int millis) {
		return millis > 0 ? "yyyy-MM-dd'T'HH:mm:ss.SSSXXX" : "yyyy-MM-dd'T'HH:mm:ssXXX";
	}
	
	private Node createDocument(String root) {
		this.doc = builder.newDocument();
		Element rootElem = ns == null ? doc.createElement(root) : doc.createElementNS(ns, root);
		doc.appendChild(rootElem);
		return rootElem;		
	}
	
	private Node createChildElement(Node parent, String childTag, String childValue) {
		if (null == doc) {
            LOGGER.log(Level.INFO, "Cannot create element: document is not created.");
			return null;
		}
		Element childElem = ns == null ? doc.createElement(childTag) : doc.createElementNS(ns, childTag);
		parent.appendChild(childElem);
		if (childValue != null) {
			childElem.setTextContent(childValue);
		}
		return childElem;
	}
	
	/**
	 * Serialize this doc into XML string
	 * @param pretty true if pretty print with indentation
	 * @return serialized XML string
	 * @throws Exception
	 */
	public String toXMLString(boolean pretty) throws Exception {
		if (null == doc) {
            LOGGER.log(Level.INFO, "No live document");
			return null;
		}
		xformer.setOutputProperty(OutputKeys.INDENT, pretty ? "yes" : "no");
			
		Writer out = new StringWriter();
		xformer.transform(new DOMSource(doc), new StreamResult(out));
		return out.toString();
	}
}
